package com.wc.ai_passage_creator.service.impl;

import java.time.LocalDateTime;
import java.util.HashMap;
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
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.mapper.ArticleMapper;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageResult;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.service.ArticleService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;

/**
 * 文章服务的 MyBatis-Flex 实现。
 */
@Service
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService {

    @Override
    public Long createArticle(ArticleState state) {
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

        this.save(article);
        return article.getId();
    }

    @Override
    public Article getByTaskId(String taskId) {
        return this.getOne(QueryWrapper.create().eq("taskId", taskId));
    }

    @Override
    public boolean updateArticle(Article article) {
        return this.updateById(article);
    }

    @Override
    public void updateStatus(Long articleId, String status, String errorMessage) {
        Article update = new Article();
        update.setId(articleId);
        update.setStatus(status);
        update.setErrorMessage(errorMessage);
        update.setUpdateTime(LocalDateTime.now());
        if ("COMPLETED".equals(status)) {
            update.setCompletedTime(LocalDateTime.now());
        }
        this.updateById(update);
    }

    @Override
    public void updateResult(Long articleId, ArticleState state) {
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
        update.setCoverImage(state.getCoverImage());
        if (state.getImageResults() != null) {
            update.setImages(JSONUtil.toJsonStr(state.getImageResults()));
        }
        update.setStatus("COMPLETED");
        update.setCompletedTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());
        this.updateById(update);
    }

    @Override
    public Page<Article> listArticleByPage(ArticleQueryRequest request, User loginUser)
    {
        long pageNum = request.getPageNum();
        long size = request.getPageSize();

        //构造查询条件
        QueryWrapper queryWrapper = QueryWrapper.create();
        queryWrapper.eq("isDelete", 0).orderBy("createTime",false);

        //非管理员只能查看自己的文章
        if(!UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole()))
        {
            queryWrapper.eq("userId",loginUser.getId());
        }
        else if(request.getUserId()!=null)
        {
            queryWrapper.eq("userId",request.getUserId());
        }

        //按照状态筛选
        if(request.getStatus()!=null)
        {
            queryWrapper.eq("status",request.getStatus());
        }

        //关键字搜索：topic 或 mainTitle 模糊匹配
        String searchKey = StrUtil.trimToNull(request.getSearchKey());
        if(searchKey!=null)
        {
            String likeValue = "%" + searchKey + "%";
            QueryCondition keywordCondition = QueryCondition.create(
                            new QueryColumn("topic"), SqlOperator.LIKE, likeValue)
                    .or(QueryCondition.create(
                            new QueryColumn("mainTitle"), SqlOperator.LIKE, likeValue));
            queryWrapper.and(keywordCondition);
        }

        //分页查询
        Page<Article> page = Page.of(pageNum, size);
        return this.page(page, queryWrapper);
    }

    @Override
    public boolean deleteArticle(Long id, User loginUser) {
        ThrowUtils.throwIf(id == null || id <= 0, ErrorCode.PARAMS_ERROR, "文章 id 不合法");

        Article article = this.getById(id);
        ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

        // 管理员可以删除任意文章；普通用户只能删除自己的
        boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
        ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()),
                ErrorCode.NO_AUTH_ERROR, "无权删除该文章");

        // 生成中的任务不允许删除，避免流水线后续回写失败
        ThrowUtils.throwIf("PENDING".equals(article.getStatus())
                        || "PROCESSING".equals(article.getStatus()),
                ErrorCode.OPERATION_ERROR, "文章正在生成中，暂时不能删除");

        // Article 配置了 @Column(isLogicDelete = true)，removeById 实际执行的是逻辑删除
        return this.removeById(id);
    }

    @Override
    public String composeFullContent(Article article) {
        String content = article.getContent();
        ThrowUtils.throwIf(StrUtil.isBlank(content), ErrorCode.OPERATION_ERROR, "正文为空");

        List<ImageResult> images = parseImages(article.getImages());
        String coverImage = article.getCoverImage();

        // 没有封面也没有配图时，完整文章就是正文本身
        if (StrUtil.isBlank(coverImage) && images.isEmpty()) {
            return content;
        }

        // 章节标题 -> 配图 URL（ImageResult 里已经带了 sectionTitle 时用得上）
        Map<String, String> urlBySection = new HashMap<>();
        // sectionTitle 为空的配图（现有流水线的常态）按出现顺序依次插到第 N 个 ## 章节末尾
        Map<Integer, String> urlBySectionOrder = new LinkedHashMap<>();
        int order = 0;
        for (ImageResult image : images) {
            if (StrUtil.isBlank(image.getUrl())) {
                continue;
            }
            // 封面已经单独放在文首，避免重复插图
            if (StrUtil.isNotBlank(coverImage) && coverImage.equals(image.getUrl())) {
                continue;
            }
            if (StrUtil.isNotBlank(image.getSectionTitle())) {
                urlBySection.put(normalizeHeading(image.getSectionTitle()), image.getUrl());
            } else {
                urlBySectionOrder.put(++order, image.getUrl());
            }
        }

        StringBuilder markdown = new StringBuilder();
        if (StrUtil.isNotBlank(coverImage)) {
            markdown.append("![](").append(coverImage).append(")\n\n");
        }

        // 封面在最前；每个 ## 章节的插图放在该章节末尾（下一个 ## 之前）
        String pendingImage = null;
        int sectionIndex = 0;
        Map<Integer, String> unusedImages = new LinkedHashMap<>(urlBySectionOrder);
        for (String line : content.split("\n", -1)) {
            if (line.startsWith("## ")) {
                if (pendingImage != null) {
                    markdown.append("![](").append(pendingImage).append(")\n\n");
                    pendingImage = null;
                }
                sectionIndex++;
                pendingImage = matchSection(urlBySection, line);
                if (pendingImage == null) {
                    pendingImage = unusedImages.remove(sectionIndex);
                }
            }
            markdown.append(line).append("\n");
        }
        if (pendingImage != null) {
            markdown.append("![](").append(pendingImage).append(")\n\n");
        }
        // 章节数少于配图数时，剩余配图追加到文末，避免丢图
        for (String url : unusedImages.values()) {
            markdown.append("![](").append(url).append(")\n\n");
        }
        return markdown.toString().trim();
    }

    /** 解析 images 字段里存的 JSON 数组，格式异常时按“没有配图”处理 */
    private List<ImageResult> parseImages(String imagesJson) {
        if (StrUtil.isBlank(imagesJson)) {
            return List.of();
        }
        try {
            return JSONUtil.toList(imagesJson, ImageResult.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 模型给的章节标题可能带或不带 "##"，统一去掉再比较 */
    private String normalizeHeading(String heading) {
        return heading.replace("#", "").trim();
    }

    private String matchSection(Map<String, String> urlBySection, String heading) {
        String current = normalizeHeading(heading);
        for (Map.Entry<String, String> entry : urlBySection.entrySet()) {
            String section = entry.getKey();
            if (!section.isEmpty()
                    && (current.contains(section) || section.contains(current))) {
                return entry.getValue();
            }
        }
        return null;
    }
}
