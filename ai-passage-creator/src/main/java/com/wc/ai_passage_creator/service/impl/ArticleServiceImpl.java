package com.wc.ai_passage_creator.service.impl;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.mapper.ArticleMapper;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.service.ArticleService;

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
        update.setFullContent(state.getFullContent());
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
}
