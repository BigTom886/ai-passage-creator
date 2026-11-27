package com.wc.ai_passage_creator.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.mybatisflex.core.constant.SqlOperator;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.wc.ai_passage_creator.constant.ArticleConstant;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.mapper.ArticleMapper;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageResult;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.PipelinePhaseEnum;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.model.vo.ArticleQuotaVO;
import com.wc.ai_passage_creator.service.ArticleService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;

/**
 * 文章服务的 MyBatis-Flex 实现。
 */
@Service
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService
{

    @Override
    public Long createArticle(ArticleState state)
    {
        Article article = new Article();
        article.setTaskId(state.getTaskId());
        article.setUserId(state.getUserId());
        article.setTopic(state.getTopic());
        article.setStyle(state.getStyle());
        article.setStatus(state.getStatus());
        article.setErrorMessage(state.getErrorMessage());
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());
        article.setIsDelete(0);
        article.setPhase(PipelinePhaseEnum.CREATED.name());
        article.setImageSources(state.getImageSources() == null || state.getImageSources().isEmpty() ? null
                : String.join(",", state.getImageSources()));

        if (state.getTitle() != null)
        {
            article.setMainTitle(state.getTitle().getMainTitle());
            article.setSubTitle(state.getTitle().getSubTitle());
        }
        if (state.getOutline() != null)
        {
            article.setOutline(JSONUtil.toJsonStr(state.getOutline()));
        }

        this.save(article);
        return article.getId();
    }

    @Override
    public Article getByTaskId(String taskId)
    {
        return this.getOne(QueryWrapper.create().eq("taskId", taskId));
    }

    @Override
    public boolean updateArticle(Article article)
    {
        return this.updateById(article);
    }

    @Override
    public void updateStatus(Long articleId, String status, String errorMessage)
    {
        Article update = new Article();
        update.setId(articleId);
        update.setStatus(status);
        update.setErrorMessage(errorMessage);
        update.setUpdateTime(LocalDateTime.now());
        if ("COMPLETED".equals(status))
        {
            update.setCompletedTime(LocalDateTime.now());
        }
        this.updateById(update);
    }

    @Override
    public void updateResult(Long articleId, ArticleState state)
    {
        Article update = new Article();
        update.setId(articleId);
        if (state.getTitle() != null)
        {
            update.setMainTitle(state.getTitle().getMainTitle());
            update.setSubTitle(state.getTitle().getSubTitle());
        }
        if (state.getOutline() != null)
        {
            update.setOutline(JSONUtil.toJsonStr(state.getOutline()));
        }
        update.setContent(state.getContent());
        update.setStyle(state.getStyle());
        update.setCoverImage(state.getCoverImage());
        if (state.getImageResults() != null)
        {
            update.setImages(JSONUtil.toJsonStr(state.getImageResults()));
        }
        update.setStatus("COMPLETED");
        update.setCompletedTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
    }

    @Override
    public void updateProgress(Long articleId, ArticleState state)
    {
        Article update = new Article();
        update.setId(articleId);
        boolean changed = false;

        if (state.getTitle() != null)
        {
            update.setMainTitle(state.getTitle().getMainTitle());
            update.setSubTitle(state.getTitle().getSubTitle());
            changed = true;
        }
        if (state.getOutline() != null)
        {
            update.setOutline(JSONUtil.toJsonStr(state.getOutline()));
            changed = true;
        }
        if (StrUtil.isNotBlank(state.getContent()))
        {
            update.setContent(state.getContent());
            changed = true;
        }
        if (!changed)
        {
            return;
        }

        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
    }

    @Override
    public Page<Article> listArticleByPage(ArticleQueryRequest request, User loginUser)
    {
        long pageNum = request.getPageNum();
        long size = request.getPageSize();

        // 构造查询条件
        QueryWrapper queryWrapper = QueryWrapper.create();
        queryWrapper.eq("isDelete", 0).orderBy("createTime", false);

        // 非管理员只能查看自己的文章
        if (!UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole()))
        {
            queryWrapper.eq("userId", loginUser.getId());
        } else if (request.getUserId() != null)
        {
            queryWrapper.eq("userId", request.getUserId());
        }

        // 按照状态筛选
        if (request.getStatus() != null)
        {
            queryWrapper.eq("status", request.getStatus());
        }

        // 关键字搜索：topic 或 mainTitle 模糊匹配
        String searchKey = StrUtil.trimToNull(request.getSearchKey());
        if (searchKey != null)
        {
            String likeValue = "%" + searchKey + "%";
            QueryCondition keywordCondition = QueryCondition
                    .create(new QueryColumn("topic"), SqlOperator.LIKE, likeValue)
                    .or(QueryCondition.create(new QueryColumn("mainTitle"), SqlOperator.LIKE, likeValue));
            queryWrapper.and(keywordCondition);
        }

        // 分页查询
        Page<Article> page = Page.of(pageNum, size);
        return this.page(page, queryWrapper);
    }

    @Override
    public int failInterruptedTasks()
    {
        Article update = new Article();
        update.setStatus("FAILED");
        update.setErrorMessage("服务重启导致生成任务中断，请重新生成");
        update.setUpdateTime(LocalDateTime.now());
        update.setPhase(PipelinePhaseEnum.FAILED.name());


        QueryWrapper wrapper = QueryWrapper.create().in("status", List.of("PENDING", "PROCESSING"));
        // 用 Mapper 条件更新，返回受影响的行数
        return getMapper().updateByQuery(update, wrapper);
    }

    @Override
    public boolean deleteArticle(Long id, User loginUser)
    {
        ThrowUtils.throwIf(id == null || id <= 0, ErrorCode.PARAMS_ERROR, "文章 id 不合法");

        Article article = this.getById(id);
        ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

        // 管理员可以删除任意文章；普通用户只能删除自己的
        boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
        ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()), ErrorCode.NO_AUTH_ERROR,
                "无权删除该文章");

        // 生成中的任务不允许删除，避免流水线后续回写失败
        ThrowUtils.throwIf("PENDING".equals(article.getStatus()) || "PROCESSING".equals(article.getStatus()),
                ErrorCode.OPERATION_ERROR, "文章正在生成中，暂时不能删除");

        // Article 配置了 @Column(isLogicDelete = true)，removeById 实际执行的是逻辑删除
        return this.removeById(id);
    }

    @Override
    public String composeFullContent(Article article)
    {
        String content = article.getContent();
        ThrowUtils.throwIf(StrUtil.isBlank(content), ErrorCode.OPERATION_ERROR, "正文为空");

        List<ImageResult> images = parseImages(article.getImages());

        // 1. 按 position 排序：并行取图时 List 顺序不可靠，position 才是计划顺序
        List<ImageResult> sortedImages = images.stream().filter(image -> StrUtil.isNotBlank(image.getUrl()))
                .sorted(Comparator.comparing(ImageResult::getPosition, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (sortedImages.isEmpty() && StrUtil.isBlank(article.getCoverImage()))
        {
            return content;
        }

        // 2. 封面：优先 type=cover，其次文章表字段，最后取第一张
        ImageResult cover = sortedImages.stream().filter(image -> "cover".equalsIgnoreCase(image.getType())).findFirst()
                .orElse(null);
        String coverUrl = cover != null ? cover.getUrl() : article.getCoverImage();
        if (StrUtil.isBlank(coverUrl) && !sortedImages.isEmpty())
        {
            cover = sortedImages.get(0);
            coverUrl = cover.getUrl();
        }

        // 3. 章节 -> 多张配图（同一章节允许多张，按 position 顺序）；无章节标题的进入待分配队列
        Map<String, List<ImageResult>> imagesBySection = new LinkedHashMap<>();
        ArrayDeque<ImageResult> unanchored = new ArrayDeque<>();
        for (ImageResult image : sortedImages)
        {
            // 封面已经单独放在文首，避免重复插入
            if (image == cover)
            {
                continue;
            }
            if (StrUtil.isNotBlank(image.getSectionTitle()))
            {
                imagesBySection.computeIfAbsent(normalizeHeading(image.getSectionTitle()), key -> new ArrayList<>())
                        .add(image);
            } else
            {
                unanchored.add(image);
            }
        }

        StringBuilder markdown = new StringBuilder();
        if (StrUtil.isNotBlank(coverUrl))
        {
            appendImage(markdown, cover, coverUrl, "封面图");
        }

        // 4. 每个 ## 章节的配图放在该章节末尾（下一个 ## 之前），一章可以放多张
        List<ImageResult> pending = new ArrayList<>();
        for (String line : content.split("\n", -1))
        {
            if (line.startsWith("## "))
            {
                appendImages(markdown, pending);
                pending.clear();

                List<ImageResult> matched = takeSectionImages(imagesBySection, line);
                if (matched != null)
                {
                    pending.addAll(matched);
                } else if (!unanchored.isEmpty())
                {
                    pending.add(unanchored.poll());
                }
            }
            markdown.append(line).append("\n");
        }
        appendImages(markdown, pending);

        // 5. 标题被改写、或章节数少于配图数时，剩余图片追加到文末，避免丢图
        imagesBySection.values().forEach(rest -> appendImages(markdown, rest));
        appendImages(markdown, new ArrayList<>(unanchored));

        return markdown.toString().trim();
    }

    /**
     * 追加一组配图（同一章节可能有多张）
     */
    private void appendImages(StringBuilder markdown, List<ImageResult> images)
    {
        if (images == null || images.isEmpty())
        {
            return;
        }
        for (ImageResult image : images)
        {
            appendImage(markdown, image, image.getUrl(), "配图");
        }
    }

    /**
     * 追加单张配图，alt 优先取模型给的描述
     */
    private void appendImage(StringBuilder markdown, ImageResult image, String url, String defaultAlt)
    {
        String alt = image == null ? defaultAlt : imageAlt(image, defaultAlt);
        markdown.append("![").append(alt).append("](").append(url).append(")\n\n");
    }

    /**
     * alt 文本：描述 > 关键词 > 兜底文案，并去掉会破坏 Markdown 语法的字符
     */
    private String imageAlt(ImageResult image, String defaultAlt)
    {
        String alt = StrUtil.isNotBlank(image.getDescription()) ? image.getDescription() : image.getKeywords();
        if (StrUtil.isBlank(alt))
        {
            return defaultAlt;
        }
        return alt.replaceAll("[\\[\\]\\r\\n]", " ").trim();
    }

    /** 解析 images 字段里存的 JSON 数组，格式异常时按“没有配图”处理 */
    private List<ImageResult> parseImages(String imagesJson)
    {
        if (StrUtil.isBlank(imagesJson))
        {
            return List.of();
        }
        try
        {
            return JSONUtil.toList(imagesJson, ImageResult.class);
        } catch (Exception e)
        {
            return List.of();
        }
    }

    /** 模型给的章节标题可能带或不带 "##"，统一去掉再比较 */
    private String normalizeHeading(String heading)
    {
        return heading.replace("#", "").trim();
    }

    /**
     * 取出与当前标题匹配的一组配图，取出后从 Map 中移除，避免重复插入
     */
    private List<ImageResult> takeSectionImages(Map<String, List<ImageResult>> imagesBySection, String heading)
    {
        String current = normalizeHeading(heading);
        Iterator<Map.Entry<String, List<ImageResult>>> iterator = imagesBySection.entrySet().iterator();
        while (iterator.hasNext())
        {
            Map.Entry<String, List<ImageResult>> entry = iterator.next();
            String section = entry.getKey();
            if (!section.isEmpty() && (current.contains(section) || section.contains(current)))
            {
                iterator.remove();
                return entry.getValue();
            }
        }
        return null;
    }

    @Override
    public void markPhase(Long articleId, PipelinePhaseEnum phase, String errorMessage)
    {
        Article update = new Article();
        update.setId(articleId);
        update.setPhase(phase.name());
        update.setStatus(phase.toStatus());
        update.setErrorMessage(errorMessage);
        update.setUpdateTime(LocalDateTime.now());
        if (phase == PipelinePhaseEnum.COMPLETED)
        {
            update.setCompletedTime(LocalDateTime.now());
        }
        this.updateById(update);
    }

    @Override
    public void updateStageResult(Long articleId, ArticleState state, PipelinePhaseEnum phase)
    {
        Article update = new Article();
        update.setId(articleId);

        if (state.getTitle() != null)
        {
            update.setMainTitle(state.getTitle().getMainTitle());
            update.setSubTitle(state.getTitle().getSubTitle());
        }
        if (state.getOutline() != null)
        {
            update.setOutline(JSONUtil.toJsonStr(state.getOutline()));
        }
        // 用户可能把正文改短甚至清空，这里不能再用 isNotBlank 判断
        if (state.getContent() != null)
        {
            update.setContent(state.getContent());
        }
        if (state.getImageResults() != null)
        {
            update.setImages(JSONUtil.toJsonStr(state.getImageResults()));
        }
        if (state.getCoverImage() != null)
        {
            update.setCoverImage(state.getCoverImage());
        }

        update.setPhase(phase.name());
        update.setStatus(phase.toStatus());
        update.setUpdateTime(LocalDateTime.now());
        if (phase == PipelinePhaseEnum.COMPLETED)
        {
            update.setCompletedTime(LocalDateTime.now());
        }
        this.updateById(update);
    }

    @Override
    public boolean advancePhase(Long articleId, PipelinePhaseEnum expected, Article patch)
    {
        patch.setUpdateTime(LocalDateTime.now());
        QueryWrapper wrapper = QueryWrapper.create().eq("id", articleId).eq("phase", expected.name());
        // 实体里 null 字段会被忽略，只 SET 传进来的值
        return getMapper().updateByQuery(patch, wrapper) > 0;
    }

    @Override
    public long countTodayByUserId(Long userId)
    {
        if (userId == null)
        {
            return 0;
        }
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        // 失败、已删除的任务都计入，避免反复失败或删除文章刷额度
        return getMapper().countCreatedSinceIncludingDeleted(userId, startOfDay);
    }

    @Override
    public ArticleQuotaVO getQuota(User user)
    {
        ThrowUtils.throwIf(user == null || user.getId() == null, ErrorCode.NOT_LOGIN_ERROR);

        long used = countTodayByUserId(user.getId());
        if (UserConstant.isVipOrAdmin(user.getUserRole()))
        {
            return ArticleQuotaVO.builder().unlimited(true).used((int) used).build();
        }

        int limit = ArticleConstant.FREE_DAILY_ARTICLE_LIMIT;
        int remaining = (int) Math.max(0, limit - used);
        return ArticleQuotaVO.builder().unlimited(false).limit(limit).used((int) used).remaining(remaining).build();
    }

}
