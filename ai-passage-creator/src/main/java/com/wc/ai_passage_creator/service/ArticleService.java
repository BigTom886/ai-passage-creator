package com.wc.ai_passage_creator.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.service.IService;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;

/**
 * 文章服务：负责 article 表的读写。
 *
 * <p>流水线只关心“生成内容”，所有落库操作都通过这里完成；
 * 以后要换存储或加字段，只改实现类即可。</p>
 */
public interface ArticleService extends IService<Article> {

    /**
     * 创建一条文章记录（生成任务开始时调用）。
     *
     * @param state 流水线上下文，至少包含 taskId / userId / topic / status
     * @return 数据库主键 id
     */
    Long createArticle(ArticleState state);

    /**
     * 按任务 ID 查询文章。
     *
     * @param taskId 任务 ID
     * @return 文章，不存在时返回 null
     */
    Article getByTaskId(String taskId);

    /**
     * 按主键更新文章（null 字段不更新）。
     *
     * @param article 待更新对象，必须带 id
     * @return 是否更新成功
     */
    boolean updateArticle(Article article);

    /**
     * 只更新任务状态。
     *
     * @param articleId    文章 id
     * @param status       PENDING / PROCESSING / COMPLETED / FAILED
     * @param errorMessage 失败原因，成功时传 null
     */
    void updateStatus(Long articleId, String status, String errorMessage);

    /**
     * 生成成功后回写全部结果（标题、大纲、正文、配图、完整图文）。
     *
     * @param articleId 文章 id
     * @param state     生成完成的流水线上下文
     */
    void updateResult(Long articleId, ArticleState state);

    /**
     * 分页查询文章列表
     * @param request 查询请求
     * @param loginUser 登录用户
     * @return 分页结果
     */
    Page<Article> listArticleByPage(ArticleQueryRequest request,User loginUser);

    /**
     * 删除文章（逻辑删除）。
     *
     * <p>普通用户只能删除自己的文章，管理员不受此限制，可以删除任意文章。</p>
     *
     * @param id        文章 id
     * @param loginUser 当前登录用户
     * @return 是否删除成功
     */
    boolean deleteArticle(Long id, User loginUser);

    /**
     * 按需合成完整图文（Markdown）：封面在最前，每个章节末尾插入对应配图。
     *
     * <p>生成流水线不再合成，只有用户查看完整文章时才调用。</p>
     *
     * @param article 已落库的文章
     * @return 带配图的 Markdown 全文
     */
    String composeFullContent(Article article);
}
