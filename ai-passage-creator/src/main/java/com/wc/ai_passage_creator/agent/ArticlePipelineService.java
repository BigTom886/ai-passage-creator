package com.wc.ai_passage_creator.agent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.constant.ArticleConstant;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImagePlan;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageRequirement;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageResult;
import com.wc.ai_passage_creator.model.dto.ArticleState.OutlineResult;
import com.wc.ai_passage_creator.model.dto.ArticleState.OutlineSection;
import com.wc.ai_passage_creator.model.dto.ArticleState.TitleResult;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.ArticleStyleEnum;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.model.enums.PipelinePhaseEnum;
import com.wc.ai_passage_creator.model.enums.SseMessageTypeEnum;
import com.wc.ai_passage_creator.model.vo.ArticleQuotaVO;
import com.wc.ai_passage_creator.service.ArticleService;
import com.wc.ai_passage_creator.service.SseEmitterManager;

import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * 分阶段流水线（Human-in-the-loop）。
 *
 * <p>
 * 每个阶段都是一个独立的线程池任务：跑完把产物和 phase 落库、推 STAGE_DONE、关 SSE，
 * 然后线程结束。等用户改稿确认时不占用任何线程，服务重启也不会丢进度。
 * </p>
 *
 * <pre>
 * CREATED → TITLE_GENERATING → WAIT_TITLE
 *         → OUTLINE_GENERATING → WAIT_OUTLINE
 *         → CONTENT_GENERATING → WAIT_CONTENT
 *         → IMAGE_GENERATING → COMPLETED
 * </pre>
 *
 * <p>
 * 不允许回退，因此不需要清理下游数据：下一个阶段永远基于上一次用户确认的结果。
 * </p>
 */
@Slf4j @Service
public class ArticlePipelineService
{

    @Resource
    private TitleAgent titleAgent;

    @Resource
    private OutlineStreamAgent outlineStreamAgent;

    @Resource
    private ContentStreamAgent contentStreamAgent;

    @Resource
    private ImageAnalysisAgent imageAnalysisAgent;

    @Resource
    private ImageAgentService imageAgentService;

    @Resource
    private ArticleService articleService;

    @Resource
    private SseEmitterManager sseEmitterManager;

    @Resource(name = "articleExecutor")
    private ThreadPoolTaskExecutor executor;

    /** 允许用户手动选择的配图方式（NANO_BANANA 无实现、PICSUM 仅系统降级） */
    private static final List<ImageMethodEnum> SELECTABLE_IMAGE_SOURCES = List.of(ImageMethodEnum.PEXELS,
            ImageMethodEnum.MERMAID, ImageMethodEnum.ICONIFY, ImageMethodEnum.EMOJI_PACK, ImageMethodEnum.SVG_DIAGRAM);

    /** 非会员可用的配图方式：表情包与 SVG 示意图为会员专享 */
    private static final List<ImageMethodEnum> FREE_IMAGE_SOURCES = List.of(ImageMethodEnum.PEXELS,
            ImageMethodEnum.MERMAID, ImageMethodEnum.ICONIFY);

    /** 会员专享的配图方式 */
    private static final List<ImageMethodEnum> VIP_ONLY_IMAGE_SOURCES = List.of(ImageMethodEnum.EMOJI_PACK,
            ImageMethodEnum.SVG_DIAGRAM);

    /** 大纲章节数量上限，防止用户粘贴超长内容把模型调用撑爆 */
    private static final int MAX_OUTLINE_SECTIONS = 12;

    // ==================== 入口：发起 + 三次人工确认 ====================

    /**
     * 第一步：校验配额与配图权限后落库，异步生成标题，结束停在 WAIT_TITLE。
     */
    public String generateArticle(String topic, String style, String imageSources, User loginUser)
    {
        ArticleQuotaVO quota = articleService.getQuota(loginUser);
        // 普通用户每天限 10 篇；会员 / 管理员不限
        ThrowUtils.throwIf(!quota.isUnlimited() && quota.getRemaining() != null && quota.getRemaining() <= 0,
                ErrorCode.OPERATION_ERROR,
                "今日免费创作额度已用完（" + quota.getLimit() + " 篇），升级会员可无限创作");

        ArticleStyleEnum styleEnum = ArticleStyleEnum.resolve(style);

        ArticleState articleState = new ArticleState();
        articleState.setTaskId(UUID.randomUUID().toString());
        articleState.setTopic(topic);
        articleState.setStyle(styleEnum.getValue());
        // 非会员未指定配图方式时，落库为可用方式列表，保证后续配图阶段也不会越权
        articleState.setImageSources(parseImageSources(imageSources, quota.isUnlimited()));
        articleState.setUserId(loginUser.getId());
        articleState.setStatus("PENDING");
        articleState.setPhase(PipelinePhaseEnum.CREATED.name());

        Long articleId = articleService.createArticle(articleState);
        articleService.markPhase(articleId, PipelinePhaseEnum.TITLE_GENERATING, null);
        submit(articleId, articleState.getTaskId(), () -> runTitleStage(articleId));
        return articleState.getTaskId();
    }

    /**
     * 人工确认标题（可改），然后生成大纲。
     */
    public void confirmTitle(Article article, String mainTitle, String subTitle)
    {
        Article patch = new Article();
        patch.setMainTitle(mainTitle);
        patch.setSubTitle(subTitle);
        patch.setPhase(PipelinePhaseEnum.OUTLINE_GENERATING.name());
        patch.setStatus(PipelinePhaseEnum.OUTLINE_GENERATING.toStatus());

        boolean advanced = articleService.advancePhase(article.getId(), PipelinePhaseEnum.WAIT_TITLE, patch);
        ThrowUtils.throwIf(!advanced, ErrorCode.OPERATION_ERROR, "标题已确认或任务状态已变化，请刷新页面");

        submit(article.getId(), article.getTaskId(), () -> runOutlineStage(article.getId()));
    }

    /**
     * 人工确认大纲（可改），然后生成正文。
     */
    public void confirmOutline(Article article, List<OutlineSection> sections)
    {
        OutlineResult outline = new OutlineResult();
        outline.setSections(normalizeSections(sections));

        Article patch = new Article();
        patch.setOutline(JSONUtil.toJsonStr(outline));
        patch.setPhase(PipelinePhaseEnum.CONTENT_GENERATING.name());
        patch.setStatus(PipelinePhaseEnum.CONTENT_GENERATING.toStatus());

        boolean advanced = articleService.advancePhase(article.getId(), PipelinePhaseEnum.WAIT_OUTLINE, patch);
        ThrowUtils.throwIf(!advanced, ErrorCode.OPERATION_ERROR, "大纲已确认或任务状态已变化，请刷新页面");

        submit(article.getId(), article.getTaskId(), () -> runContentStage(article.getId()));
    }

    /**
     * 人工确认正文（可改），然后生成配图并完成。
     */
    public void confirmContent(Article article, String content)
    {
        Article patch = new Article();
        patch.setContent(content);
        patch.setPhase(PipelinePhaseEnum.IMAGE_GENERATING.name());
        patch.setStatus(PipelinePhaseEnum.IMAGE_GENERATING.toStatus());

        boolean advanced = articleService.advancePhase(article.getId(), PipelinePhaseEnum.WAIT_CONTENT, patch);
        ThrowUtils.throwIf(!advanced, ErrorCode.OPERATION_ERROR, "正文已确认或任务状态已变化，请刷新页面");

        submit(article.getId(), article.getTaskId(), () -> runImageStage(article.getId()));
    }

    // ==================== 四个阶段任务 ====================

    private void runTitleStage(Long articleId)
    {
        Article article = articleService.getById(articleId);
        if (article == null)
        {
            return;
        }
        String taskId = article.getTaskId();
        ArticleState state = ArticleState.from(article);
        try
        {
            String styleGuide = ArticleStyleEnum.resolve(state.getStyle()).getPromptGuide();
            state.setCurrentStep("TITLE");
            sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成标题");

            // 包一层可观测性作用域：这一阶段内产生的 span 都会带上 sessionId = taskId
            TitleResult title = LangfuseSession.run(taskId, article.getUserId(),
                    PipelinePhaseEnum.TITLE_GENERATING.name(), "文章创作 · 生成标题",
                    () -> titleAgent.generateTitle(state.getTopic(), styleGuide));
            state.setTitle(title);

            articleService.updateStageResult(articleId, state, PipelinePhaseEnum.WAIT_TITLE);
            sendJson(taskId, SseMessageTypeEnum.AGENT1_COMPLETE, title);
            sendStageDone(taskId, PipelinePhaseEnum.WAIT_TITLE);
        } catch (Exception e)
        {
            fail(articleId, taskId, "标题生成失败", e);
        } finally
        {
            sseEmitterManager.complete(taskId);
        }
    }

    private void runOutlineStage(Long articleId)
    {
        Article article = articleService.getById(articleId);
        if (article == null)
        {
            return;
        }
        String taskId = article.getTaskId();
        ArticleState state = ArticleState.from(article);
        try
        {
            String styleGuide = ArticleStyleEnum.resolve(state.getStyle()).getPromptGuide();
            OutlineResult outline = LangfuseSession.run(taskId, article.getUserId(),
                    PipelinePhaseEnum.OUTLINE_GENERATING.name(), "文章创作 · 生成大纲",
                    () -> {
                        state.setCurrentStep("OUTLINE");
                        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成大纲");
                        return streamOutline(state, state.getTitle(), styleGuide);
                    });
            state.setOutline(outline);

            articleService.updateStageResult(articleId, state, PipelinePhaseEnum.WAIT_OUTLINE);
            sendJson(taskId, SseMessageTypeEnum.AGENT2_COMPLETE, outline);
            sendStageDone(taskId, PipelinePhaseEnum.WAIT_OUTLINE);
        } catch (Exception e)
        {
            fail(articleId, taskId, "大纲生成失败", e);
        } finally
        {
            sseEmitterManager.complete(taskId);
        }
    }

    private void runContentStage(Long articleId)
    {
        Article article = articleService.getById(articleId);
        if (article == null)
        {
            return;
        }
        String taskId = article.getTaskId();
        ArticleState state = ArticleState.from(article);
        try
        {
            String styleGuide = ArticleStyleEnum.resolve(state.getStyle()).getPromptGuide();
            String content = LangfuseSession.run(taskId, article.getUserId(),
                    PipelinePhaseEnum.CONTENT_GENERATING.name(), "文章创作 · 生成正文",
                    () -> {
                        state.setCurrentStep("CONTENT");
                        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成正文");
                        return streamContent(state, styleGuide);
                    });
            state.setContent(content);

            articleService.updateStageResult(articleId, state, PipelinePhaseEnum.WAIT_CONTENT);
            sendJson(taskId, SseMessageTypeEnum.AGENT3_COMPLETE, Map.of("content", content));
            sendStageDone(taskId, PipelinePhaseEnum.WAIT_CONTENT);
        } catch (Exception e)
        {
            fail(articleId, taskId, "正文生成失败", e);
        } finally
        {
            sseEmitterManager.complete(taskId);
        }
    }

    private void runImageStage(Long articleId)
    {
        Article article = articleService.getById(articleId);
        if (article == null)
        {
            return;
        }
        String taskId = article.getTaskId();
        ArticleState state = ArticleState.from(article);
        try
        {
            String styleGuide = ArticleStyleEnum.resolve(state.getStyle()).getPromptGuide();
            String imageSourceGuide = imageSourceGuide(state);

            LangfuseSession.run(taskId, article.getUserId(),
                    PipelinePhaseEnum.IMAGE_GENERATING.name(), "文章创作 · 生成配图",
                    () -> {
                        // 配图分析基于「用户确认后的正文」，所以章节标题天然一致
                        state.setCurrentStep("IMAGE_PLAN");
                        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在分析配图需求");
                        ImagePlan imagePlan = imageAnalysisAgent.analyzeImages(state.getTitle().getMainTitle(),
                                state.getContent(), styleGuide, imageSourceGuide);
                        List<ImageRequirement> requirements = imagePlan.getRequirements() == null ? List.of()
                                : imagePlan.getRequirements();
                        // 双保险：模型若给出越权的配图方式，改回用户允许的方式
                        restrictImageMethods(requirements, state.getImageSources());
                        state.setImageRequirements(requirements);
                        sendJson(taskId, SseMessageTypeEnum.AGENT4_COMPLETE, requirements);

                        state.setCurrentStep("IMAGE");
                        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成配图");
                        imageAgentService.agent5GenerateImages(state,
                                message -> sseEmitterManager.send(taskId, message));
                        return state;
                    });

            List<ImageResult> images = state.getImageResults() == null ? List.of() : state.getImageResults();
            Map<String, Object> imageSummary = new HashMap<>();
            imageSummary.put("images", images);
            imageSummary.put("coverImage", state.getCoverImage());
            sendJson(taskId, SseMessageTypeEnum.AGENT5_COMPLETE, imageSummary);

            articleService.updateStageResult(articleId, state, PipelinePhaseEnum.COMPLETED);

            Map<String, Object> data = new HashMap<>();
            data.put("taskId", taskId);
            data.put("articleId", articleId);
            sendJson(taskId, SseMessageTypeEnum.ALL_COMPLETE, data);
        } catch (Exception e)
        {
            fail(articleId, taskId, "配图生成失败", e);
        } finally
        {
            sseEmitterManager.complete(taskId);
        }
    }

    // ==================== 线程池 / 事件 ====================

    private void submit(Long articleId, String taskId, Runnable task)
    {
        try
        {
            executor.execute(task);
        } catch (TaskRejectedException e)
        {
            log.warn("生成任务被线程池拒绝, taskId={}", taskId, e);
            fail(articleId, taskId, "系统繁忙，请稍后重试", e);
        }
    }

    private void fail(Long articleId, String taskId, String prefix, Exception e)
    {
        log.error("{}，taskId={}", prefix, taskId, e);
        String message = prefix.contains("：") ? prefix : prefix + "：" + errorMessage(e);
        articleService.markPhase(articleId, PipelinePhaseEnum.FAILED, message);
        sendText(taskId, SseMessageTypeEnum.ERROR, message);
    }

    private void sendStageDone(String taskId, PipelinePhaseEnum phase)
    {
        sendJson(taskId, SseMessageTypeEnum.STAGE_DONE, Map.of("phase", phase.name()));
    }

    private void sendText(String taskId, SseMessageTypeEnum type, String content)
    {
        sseEmitterManager.send(taskId, type.getStreamingPrefix() + content);
    }

    private void sendJson(String taskId, SseMessageTypeEnum type, Object data)
    {
        sseEmitterManager.send(taskId, type.getStreamingPrefix() + JSONUtil.toJsonStr(data));
    }

    // ==================== 大纲 / 正文流式（逻辑与原来一致） ====================

    private OutlineResult streamOutline(ArticleState state, TitleResult title, String styleGuide)
    {
        StringBuilder buffer = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        TokenStream tokenStream = outlineStreamAgent.generateOutline(title.getMainTitle(), title.getSubTitle(),
                styleGuide);

        tokenStream.onPartialResponse(token ->
        {
            if (token == null || token.isEmpty())
            {
                return;
            }
            synchronized (buffer)
            {
                buffer.append(token);
            }
            sendText(state.getTaskId(), SseMessageTypeEnum.AGENT2_STREAMING, token);
        }).onCompleteResponse(response ->
        {
            if (response != null && response.aiMessage() != null && response.aiMessage().text() != null
                    && !response.aiMessage().text().isBlank())
            {
                synchronized (buffer)
                {
                    buffer.setLength(0);
                    buffer.append(response.aiMessage().text());
                }
            }
            done.countDown();
        }).onError(error ->
        {
            failure.set(error);
            done.countDown();
        });

        tokenStream.start();

        try
        {
            if (!done.await(ArticleConstant.OUTLINE_STREAM_TIMEOUT_MS, TimeUnit.MILLISECONDS))
            {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "大纲生成超时");
            }
        } catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "大纲生成被中断");
        }

        if (failure.get() != null)
        {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "大纲生成失败：" + errorMessage(failure.get()));
        }

        String markdown;
        synchronized (buffer)
        {
            markdown = buffer.toString();
        }
        ThrowUtils.throwIf(markdown.isBlank(), ErrorCode.OPERATION_ERROR, "大纲生成结果为空");
        return parseOutlineMarkdown(markdown);
    }

    private OutlineResult parseOutlineMarkdown(String markdown)
    {
        List<OutlineSection> sections = new ArrayList<>();
        OutlineSection current = null;

        for (String rawLine : markdown.split("\n"))
        {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("```"))
            {
                continue;
            }
            if (line.startsWith("#"))
            {
                String heading = line.replaceAll("^#+", "").trim();
                if (heading.isEmpty())
                {
                    continue;
                }
                current = new OutlineSection();
                current.setTitle(heading);
                current.setPoints(new ArrayList<>());
                sections.add(current);
                continue;
            }
            if (current != null && (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("· ")))
            {
                String point = line.substring(2).trim();
                if (!point.isEmpty())
                {
                    current.getPoints().add(point);
                }
            }
        }

        ThrowUtils.throwIf(sections.isEmpty(), ErrorCode.OPERATION_ERROR, "大纲解析失败，未识别到章节");
        OutlineResult result = new OutlineResult();
        result.setSections(sections);
        return result;
    }

    private String streamContent(ArticleState state, String styleGuide)
    {
        String outlineJson = JSONUtil.toJsonStr(state.getOutline());
        StringBuilder content = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        TokenStream tokenStream = contentStreamAgent.generateContent(state.getTitle().getMainTitle(),
                state.getTitle().getSubTitle(), outlineJson, styleGuide);

        tokenStream.onPartialResponse(token ->
        {
            if (token == null || token.isEmpty())
            {
                return;
            }
            synchronized (content)
            {
                content.append(token);
            }
            sendText(state.getTaskId(), SseMessageTypeEnum.AGENT3_STREAMING, token);
        }).onCompleteResponse(response ->
        {
            if (response != null && response.aiMessage() != null && response.aiMessage().text() != null
                    && !response.aiMessage().text().isBlank())
            {
                synchronized (content)
                {
                    content.setLength(0);
                    content.append(response.aiMessage().text());
                }
            }
            done.countDown();
        }).onError(error ->
        {
            failure.set(error);
            done.countDown();
        });

        tokenStream.start();

        try
        {
            if (!done.await(ArticleConstant.CONTENT_STREAM_TIMEOUT_MS, TimeUnit.MILLISECONDS))
            {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "正文生成超时");
            }
        } catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "正文生成被中断");
        }

        if (failure.get() != null)
        {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "正文生成失败：" + errorMessage(failure.get()));
        }

        String text;
        synchronized (content)
        {
            text = content.toString();
        }
        ThrowUtils.throwIf(text.isBlank(), ErrorCode.OPERATION_ERROR, "正文生成结果为空");
        return text;
    }

    // ==================== 工具 ====================

    /**
     * 用户提交的大纲只保留 title / points，去掉空章节、空要点，并限制条数。
     */
    private List<OutlineSection> normalizeSections(List<OutlineSection> sections)
    {
        ThrowUtils.throwIf(sections == null || sections.isEmpty(), ErrorCode.PARAMS_ERROR, "大纲至少需要一个章节");

        List<OutlineSection> result = new ArrayList<>();
        for (OutlineSection section : sections)
        {
            if (section == null || StrUtil.isBlank(section.getTitle()))
            {
                continue;
            }
            OutlineSection item = new OutlineSection();
            item.setTitle(section.getTitle().trim());
            item.setPoints(section.getPoints() == null ? new ArrayList<>()
                    : section.getPoints().stream().filter(StrUtil::isNotBlank).map(String::trim)
                            .collect(java.util.stream.Collectors.toCollection(ArrayList::new)));
            result.add(item);
            if (result.size() >= MAX_OUTLINE_SECTIONS)
            {
                break;
            }
        }
        ThrowUtils.throwIf(result.isEmpty(), ErrorCode.PARAMS_ERROR, "大纲至少需要一个有效章节");
        return result;
    }

    /**
     * 解析并校验用户选择的配图方式。
     *
     * <ul>
     * <li>非会员选择表情包 / SVG 会直接拒绝，避免绕过前端限制；</li>
     * <li>非会员未选择时，默认落库为免费可用的三种方式，保证配图阶段也受限；</li>
     * <li>会员未选择时为空，表示不限制。</li>
     * </ul>
     */
    private List<String> parseImageSources(String imageSources, boolean unlimited)
    {
        List<ImageMethodEnum> requested = new ArrayList<>();
        if (StrUtil.isNotBlank(imageSources))
        {
            for (String raw : imageSources.split(","))
            {
                ImageMethodEnum method = ImageMethodEnum.getByValue(raw.trim().toUpperCase(Locale.ROOT));
                if (method != null && SELECTABLE_IMAGE_SOURCES.contains(method))
                {
                    requested.add(method);
                }
            }
        }

        if (!unlimited)
        {
            boolean vipOnlyRequested = requested.stream().anyMatch(VIP_ONLY_IMAGE_SOURCES::contains);
            ThrowUtils.throwIf(vipOnlyRequested, ErrorCode.OPERATION_ERROR,
                    "表情包、SVG 为会员专享配图方式，升级会员后可使用");
            if (requested.isEmpty())
            {
                return FREE_IMAGE_SOURCES.stream().map(ImageMethodEnum::getValue).toList();
            }
        }

        return requested.stream().map(ImageMethodEnum::getValue).distinct().toList();
    }

    /**
     * 兜底限制配图方式：模型可能不遵守提示词，这里把越权的 imageSource 改成允许的第一种。
     *
     * @param requirements   模型给出的配图需求
     * @param allowedSources 文章落库时允许的配图方式；为空表示不限制
     */
    private void restrictImageMethods(List<ImageRequirement> requirements, List<String> allowedSources)
    {
        if (requirements == null || requirements.isEmpty() || allowedSources == null || allowedSources.isEmpty())
        {
            return;
        }
        ImageMethodEnum fallback = allowedSources.stream().map(ImageMethodEnum::getByValue).filter(Objects::nonNull)
                .findFirst().orElse(ImageMethodEnum.PEXELS);

        for (ImageRequirement requirement : requirements)
        {
            String source = requirement.getImageSource();
            boolean allowed = source != null
                    && allowedSources.stream().anyMatch(value -> value.equalsIgnoreCase(source));
            if (!allowed)
            {
                requirement.setImageSource(fallback.getValue());
            }
        }
    }

    private String imageSourceGuide(ArticleState state)
    {
        List<String> sources = state.getImageSources();
        if (sources == null || sources.isEmpty())
        {
            return "不限，按文章风格自行选择合适的方式";
        }
        return "只能从以下方式中选择：" + String.join("、", sources);
    }

    private String errorMessage(Throwable e)
    {
        String message = e.getMessage();
        if (message == null || message.isBlank())
        {
            message = e.getClass().getSimpleName();
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
