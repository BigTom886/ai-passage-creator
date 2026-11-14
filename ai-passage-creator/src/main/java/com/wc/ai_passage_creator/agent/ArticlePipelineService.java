package com.wc.ai_passage_creator.agent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import com.mybatisflex.core.query.QueryWrapper;
import com.wc.ai_passage_creator.constant.ArticleConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.mapper.ArticleMapper;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImagePlan;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageRequirement;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageResult;
import com.wc.ai_passage_creator.model.dto.ArticleState.OutlineResult;
import com.wc.ai_passage_creator.model.dto.ArticleState.TitleResult;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.enums.SseMessageTypeEnum;
import com.wc.ai_passage_creator.service.SseEmitterManager;

import cn.hutool.core.lang.UUID;
import cn.hutool.json.JSONUtil;
import dev.langchain4j.service.TokenStream;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ArticlePipelineService {

    @Resource
    private TitleAgent titleAgent; // 标题智能体

    @Resource
    private OutlineAgent outlineAgent; // 大纲智能体

    @Resource
    private ContentStreamAgent contentStreamAgent; // 正文智能体（流式）

    @Resource
    private ImageAnalysisAgent imageAnalysisAgent; // 图片分析智能体

    @Resource
    private ImageAgentService imageAgentService; // 图片搜索智能体（其实没有调用大模型）

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private SseEmitterManager sseEmitterManager;

    @Resource(name = "articleExecutor")
    private ThreadPoolTaskExecutor executor;

    /**
     * 先落库拿到 taskId，再异步跑完流水线。
     */
    public String generateArticle(String topic, Long userId)
    {
        ArticleState articleState = new ArticleState();
        articleState.setTaskId(UUID.randomUUID().toString());
        articleState.setTopic(topic);
        articleState.setUserId(userId);
        articleState.setStatus("PENDING");

        //先落库，再丢给线程池执行
        Article article = toArticle(articleState);
        articleMapper.insert(article);
        Long articleId = article.getId();

        try {
            executor.execute(() -> execute(articleId, articleState));
        } catch (TaskRejectedException e) {
            log.warn("文章生成任务被线程池拒绝, taskId={}", articleState.getTaskId(), e);
            String message = "系统繁忙，请稍后重试";
            markStatus(articleId, "FAILED", message);
            sendText(articleState.getTaskId(), SseMessageTypeEnum.ERROR, message);
            sseEmitterManager.complete(articleState.getTaskId());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, message);
        }

        return articleState.getTaskId();
    }

    // 执行流水线
    private void execute(Long articleId, ArticleState state) {
        markStatus(articleId, "PROCESSING", null);
        try {
            run(state);
            persistFinal(articleId, state);

            Map<String, Object> data = new HashMap<>();
            data.put("taskId", state.getTaskId());
            data.put("articleId", articleId);
            sendJson(state.getTaskId(), SseMessageTypeEnum.ALL_COMPLETE, data);
            sseEmitterManager.complete(state.getTaskId());
        } catch (Exception e) {
            log.error("文章生成失败, taskId={}", state.getTaskId(), e);
            String message = errorMessage(e);
            markStatus(articleId, "FAILED", message);
            sendText(state.getTaskId(), SseMessageTypeEnum.ERROR, message);
            sseEmitterManager.complete(state.getTaskId());
        }
    }

    // 更新状态
    private void markStatus(Long articleId, String status, String errorMessage) {
        Article update = new Article();
        update.setId(articleId);
        update.setStatus(status);
        update.setErrorMessage(errorMessage);
        update.setUpdateTime(LocalDateTime.now());
        if ("COMPLETED".equals(status)) {
            update.setCompletedTime(LocalDateTime.now());
        }
        articleMapper.update(update);
    }

    /**
     * 生成成功后一次性回写全部结果，保证 SSE 断开后仍能通过 taskId 查到完整文章。
     */
    private void persistFinal(Long articleId, ArticleState state) {
        Article update = new Article();
        update.setId(articleId);
        if (state.getTitle() != null) {
            update.setMainTitle(state.getTitle().getMainTitle());
            update.setSubTitle(state.getTitle().getSubTitle());
        }
        if (state.getOutline() != null) {
            update.setOutline(JSONUtil.toJsonStr(state.getOutline()));
        }
        update.setContent(state.getContent());
        update.setFullContent(state.getFullContent());
        update.setCoverImage(state.getCoverImage());
        if (state.getImageResults() != null) {
            update.setImages(JSONUtil.toJsonStr(state.getImageResults()));
        }
        update.setStatus("COMPLETED");
        update.setCompletedTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());
        articleMapper.update(update);
    }

    /**
     * 按任务ID查询
     */
    public Article getByTaskId(String taskId)
    {
        return articleMapper.selectOneByQuery(QueryWrapper.create().eq("taskId",taskId));
    }

    private void run(ArticleState state)
    {
        String taskId = state.getTaskId();

        //1.生成标题
        state.setCurrentStep("TITLE");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成标题");
        TitleResult title = titleAgent.generateTitle(state.getTopic());
        state.setTitle(title);
        sendJson(taskId, SseMessageTypeEnum.AGENT1_COMPLETE, title);

        //2.生成大纲
        state.setCurrentStep("OUTLINE");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成大纲");
        OutlineResult outline = outlineAgent.generateOutline(title.getMainTitle(), title.getSubTitle());
        state.setOutline(outline);
        sendJson(taskId, SseMessageTypeEnum.AGENT2_COMPLETE, outline);

        //3.生成正文（流式）
        state.setCurrentStep("CONTENT");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在生成正文");
        String content = streamContent(state);
        state.setContent(content);
        sendJson(taskId, SseMessageTypeEnum.AGENT3_COMPLETE, Map.of("content", content));

        //4.生成图片计划
        state.setCurrentStep("IMAGE_PLAN");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在分析配图需求");
        ImagePlan imagePlan = imageAnalysisAgent.analyzeImages(title.getMainTitle(), content);
        List<ImageRequirement> requirements = imagePlan.getRequirements() == null
                ? List.of() : imagePlan.getRequirements();
        state.setImageRequirements(requirements);
        sendJson(taskId, SseMessageTypeEnum.AGENT4_COMPLETE, requirements);

        //5.搜索图片（逐张推送）
        state.setCurrentStep("IMAGE");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在搜索配图");
        List<ImageResult> images = fetchImages(state, requirements);
        state.setImageResults(images);

        Map<String, Object> imageSummary = new HashMap<>();
        imageSummary.put("images", images);
        imageSummary.put("coverImage", state.getCoverImage());
        sendJson(taskId, SseMessageTypeEnum.AGENT5_COMPLETE, imageSummary);

        //6.生成完整图文
        state.setCurrentStep("COMPOSE");
        sendText(taskId, SseMessageTypeEnum.STEP_START, "正在合成图文");
        String fullContent = compose(state);
        state.setFullContent(fullContent);
        sendJson(taskId, SseMessageTypeEnum.MERGE_COMPLETE, Map.of("fullContent", fullContent));
    }

    /**
     * 发送纯文本消息，格式：TYPE:内容
     * 例如 STEP_START:正在生成标题
     */
    private void sendText(String taskId, SseMessageTypeEnum type, String content) {
        sseEmitterManager.send(taskId, type.getStreamingPrefix() + content);
    }

    /**
     * 发送结构化消息，格式：TYPE:JSON
     * JSON 会把换行转义成 \n，保证一条 SSE 消息在物理上只有一行。
     */
    private void sendJson(String taskId, SseMessageTypeEnum type, Object data) {
        sseEmitterManager.send(taskId, type.getStreamingPrefix() + JSONUtil.toJsonStr(data));
    }

    /**
     * 正文流式生成：逐个 token 推给 SSE，阻塞等待本轮流结束。
     */
    private String streamContent(ArticleState state) {
        String outlineJson = JSONUtil.toJsonStr(state.getOutline());
        StringBuilder content = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        TokenStream tokenStream = contentStreamAgent.generateContent(
                state.getTitle().getMainTitle(),
                state.getTitle().getSubTitle(),
                outlineJson);

        tokenStream
                .onPartialResponse(token -> {
                    if (token == null || token.isEmpty()) {
                        return;
                    }
                    synchronized (content) {
                        content.append(token);
                    }
                    sendText(state.getTaskId(), SseMessageTypeEnum.AGENT3_STREAMING, token);
                })
                .onCompleteResponse(response -> {
                    // 以模型返回的完整文本为准，避免 token 拼接误差
                    if (response != null && response.aiMessage() != null
                            && response.aiMessage().text() != null
                            && !response.aiMessage().text().isBlank()) {
                        synchronized (content) {
                            content.setLength(0);
                            content.append(response.aiMessage().text());
                        }
                    }
                    done.countDown();
                })
                .onError(error -> {
                    failure.set(error);
                    done.countDown();
                });

        tokenStream.start();

        try {
            if (!done.await(ArticleConstant.CONTENT_STREAM_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "正文生成超时");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "正文生成被中断");
        }

        if (failure.get() != null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR,
                    "正文生成失败：" + errorMessage(failure.get()));
        }

        String text;
        synchronized (content) {
            text = content.toString();
        }
        ThrowUtils.throwIf(text.isBlank(), ErrorCode.OPERATION_ERROR, "正文生成结果为空");
        return text;
    }

    /**
     * 逐张取图并推送 IMAGE_COMPLETE，同时确定封面图。
     */
    private List<ImageResult> fetchImages(ArticleState state, List<ImageRequirement> requirements) {
        List<ImageResult> images = new ArrayList<>();
        ImageResult positionOneImage = null;
        int total = requirements.size();

        for (int i = 0; i < total; i++) {
            ImageRequirement requirement = requirements.get(i);
            ImageResult image = imageAgentService.fetch(requirement);
            images.add(image);

            if ("cover".equalsIgnoreCase(requirement.getType()) && state.getCoverImage() == null) {
                state.setCoverImage(image.getUrl());
            }
            if (Integer.valueOf(1).equals(requirement.getPosition())) {
                positionOneImage = image;
            }

            Map<String, Object> data = new HashMap<>();
            data.put("index", i + 1);
            data.put("total", total);
            data.put("image", image);
            sendJson(state.getTaskId(), SseMessageTypeEnum.IMAGE_COMPLETE, data);
        }

        // 没有显式 cover 时，用第一张图兜底，保证 compose 能插入封面
        if (state.getCoverImage() == null && positionOneImage != null) {
            state.setCoverImage(positionOneImage.getUrl());
        }
        return images;
    }

    /**
     * 把正文和配图合成完整图文：
     * 封面放最前面，正文插图插在对应章节的末尾（下一个 ## 标题之前）
     */
    private String compose(ArticleState state) {
        String content = state.getContent();
        ThrowUtils.throwIf(content == null || content.isBlank(), ErrorCode.PARAMS_ERROR, "正文为空");

        if (state.getCoverImage() == null || state.getImageRequirements() == null) {
            return content;
        }
        //   章节标题和位置对应关系
        Map<Integer, String> sectionByPosition = new HashMap<>();
        for (ArticleState.ImageRequirement req : state.getImageRequirements()) {
            if (req.getSectionTitle() != null && !req.getSectionTitle().isBlank()) {
                sectionByPosition.put(req.getPosition(), req.getSectionTitle());
            }
        }

        //   章节标题和图片URL对应关系
        Map<String, String> urlBySection = new HashMap<>();
        String cover = state.getCoverImage();
        for (ArticleState.ImageResult img : state.getImageResults()) {
            if (img.getUrl() == null) {
                continue;
            }
            String section = sectionByPosition.get(img.getPosition());
            if (section != null) {
                urlBySection.put(section, img.getUrl());
            }
        }

        //   封面图放最前面，正文插图插在对应章节的末尾（下一个 ## 标题之前）
        StringBuilder sb = new StringBuilder();
        if (cover != null) {
            sb.append("![](").append(cover).append(")\n\n");
        }

        //   当前正文行
        String pending = null;
        for (String line : content.split("\n", -1)) {
            boolean heading = line.startsWith("## ");
            if (heading && pending != null) {
                sb.append("![](").append(pending).append(")\n\n");
                pending = null;
            }
            sb.append(line).append("\n");
            if (heading) {
                pending = matchSection(urlBySection, line);
            }
        }
        if (pending != null) {
            sb.append("![](").append(pending).append(")\n\n");
        }
        return sb.toString().trim();
    }

    /**
     * 模型给的章节标题可能带或不带 "##"，两边都去掉再比
     */
    private String matchSection(Map<String, String> urlBySection, String heading) {
        String h = heading.replace("#", "").trim();
        for (Map.Entry<String, String> entry : urlBySection.entrySet()) {
            String t = entry.getKey().replace("#", "").trim();
            if (!t.isEmpty() && (h.contains(t) || t.contains(h))) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Article toArticle(ArticleState state) {
        Article article = new Article();
        article.setTaskId(state.getTaskId());
        article.setUserId(state.getUserId());
        article.setTopic(state.getTopic());
        article.setStatus(state.getStatus());
        article.setErrorMessage(state.getErrorMessage());
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());
        article.setIsDelete(0);

        if (state.getTitle() != null) {
            article.setMainTitle(state.getTitle().getMainTitle());
            article.setSubTitle(state.getTitle().getSubTitle());
        }
        if (state.getOutline() != null) {
            article.setOutline(JSONUtil.toJsonStr(state.getOutline()));
        }
        return article;
    }

    private String errorMessage(Throwable e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            message = e.getClass().getSimpleName();
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
