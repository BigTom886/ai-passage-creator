package com.wc.ai_passage_creator.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.service.IService;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.PipelinePhaseEnum;
import com.wc.ai_passage_creator.model.vo.ArticleQuotaVO;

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
     * 生成过程中回写已完成的中间结果（标题 / 大纲 / 正文），
     * 让「生成中」的详情页能通过轮询看到进度，而不是空白。
     *
     * @param articleId 文章 id
     * @param state     当前流水线上下文，只写入已生成的字段
     */
    void updateProgress(Long articleId, ArticleState state);

    /**
     * 分页查询文章列表
     * @param request 查询请求
     * @param loginUser 登录用户
     * @return 分页结果
     */
    Page<Article> listArticleByPage(ArticleQueryRequest request,User loginUser);

    /**
     * 服务重启后，把残留的 PENDING / PROCESSING 任务标记为失败。
     *
     * <p>流水线跑在进程内的线程池里，重启会直接中断，数据库里的状态会永远停在
     * “生成中”，导致前端一直轮询。启动时统一清理一次。</p>
     *
     * @return 被标记为失败的任务数
     */
    int failInterruptedTasks();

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


    /**
     * 只推进阶段（生成开始 / 失败），不动业务字段。
     */
    void markPhase(Long articleId, PipelinePhaseEnum phase, String errorMessage);

    /**
     * 阶段生成结束：一次性写入该阶段产物 + 阶段 + 状态。
     */
    void updateStageResult(Long articleId, ArticleState state, PipelinePhaseEnum phase);

    /**
     * 条件推进：只有当前 phase 等于 expected 才更新，天然防重复点击与并发。
     *
     * @return 是否真的更新了（false 表示状态已变化）
     */
    boolean advancePhase(Long articleId, PipelinePhaseEnum expected, Article patch);

    /**
     * 统计用户今天创建的文章任务数（生成失败也算一次，避免反复失败刷额度）。
     *
     * @param userId 用户 id
     * @return 今日已创建的任务数
     */
    long countTodayByUserId(Long userId);

    /**
     * 查询用户的今日创作配额：会员 / 管理员不限次数，普通用户每天固定上限。
     *
     * @param user 当前登录用户
     * @return 配额信息
     */
    ArticleQuotaVO getQuota(User user);

}
