package com.wc.ai_passage_creator.controller;

import org.springframework.http.MediaType;

import com.mybatisflex.core.paginate.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.wc.ai_passage_creator.agent.ArticlePipelineService;
import com.wc.ai_passage_creator.agent.ContentAgent;
import com.wc.ai_passage_creator.agent.ImageAnalysisAgent;
import com.wc.ai_passage_creator.agent.OutlineAgent;
import com.wc.ai_passage_creator.agent.TitleAgent;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.DeleteRequest;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.vo.ArticleVO;
import com.wc.ai_passage_creator.service.ArticleService;
import com.wc.ai_passage_creator.service.ImageService;
import com.wc.ai_passage_creator.service.SseEmitterManager;
import com.wc.ai_passage_creator.service.impl.UserService;

import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Tag(name="文章生成")
@RestController 
@RequestMapping("/article")
public class ArticleController {

    private final TitleAgent titleAgent;
    private final OutlineAgent outlineAgent;
    private final ContentAgent contentAgent;
    private final ImageAnalysisAgent imageAnalysisAgent;
    private final ImageService imageService;
    private final ArticlePipelineService pipelineService;
    private final ArticleService articleService;
    private final UserService userService;
    private final SseEmitterManager sseEmitterManager;

    public ArticleController(TitleAgent titleAgent, OutlineAgent outlineAgent, ContentAgent contentAgent,
                    ImageAnalysisAgent imageAnalysisAgent,ImageService imageService
                ,ArticlePipelineService pipelineService,ArticleService articleService
                ,UserService userService,SseEmitterManager sseEmitterManager)
                {
                this.titleAgent = titleAgent;
                this.outlineAgent = outlineAgent;
                this.contentAgent = contentAgent;
                this.imageAnalysisAgent = imageAnalysisAgent;
                this.imageService = imageService;
                this.pipelineService = pipelineService;
                this.articleService = articleService;
                this.userService = userService;
                this.sseEmitterManager = sseEmitterManager;
    }

    @Operation(summary="智能体1：生成标题（临时验证接口）")
    @GetMapping ("/title")
    public  BaseResponse<ArticleState.TitleResult> title(@RequestParam  String topic)
    {
        return ResultUtils.success(titleAgent.generateTitle(topic));
    }

    @Operation(summary="智能体2：生成大纲（临时验证接口）")
    @GetMapping ("/outline")
    public  BaseResponse<ArticleState.OutlineResult> outline(@RequestParam String topic)
    {
        ArticleState.TitleResult title = titleAgent.generateTitle(topic);
        ArticleState.OutlineResult outlineResult=outlineAgent.generateOutline(title.getMainTitle(), title.getSubTitle());
        return ResultUtils.success(outlineResult);
    }

    @Operation(summary="智能体3：生成正文（临时验证接口）")
    @GetMapping ("/content")
    public  BaseResponse<String> content(@RequestParam String topic)
    {
        ArticleState.TitleResult title = titleAgent.generateTitle(topic);
        ArticleState.OutlineResult outlineResult=outlineAgent.generateOutline(title.getMainTitle(), title.getSubTitle());

        //大纲对象转化为json字符串
        String outlinetext=JSONUtil.toJsonStr(outlineResult);

        String contentResult=contentAgent.generateContent(title.getMainTitle(), title.getSubTitle(), outlinetext);
        return ResultUtils.success(contentResult);
    }

    @Operation(summary = "智能体4：配图分析（临时验证接口）")
    @GetMapping("/image-plan")
    public BaseResponse<ArticleState.ImagePlan> imagePlan(@RequestParam String topic) {
        ArticleState.TitleResult title = titleAgent.generateTitle(topic);
        ArticleState.OutlineResult outline =
            outlineAgent.generateOutline(title.getMainTitle(), title.getSubTitle());
            
        String outlineText = cn.hutool.json.JSONUtil.toJsonStr(outline);
        String content = contentAgent.generateContent(
            title.getMainTitle(), title.getSubTitle(), outlineText);

        return ResultUtils.success(
            imageAnalysisAgent.analyzeImages(title.getMainTitle(), content));
        }

    @Operation(summary = "配图链路自测：搜索并返回图片地址")
    @GetMapping("/image-test")
    public BaseResponse<String> imageTest(@RequestParam String keywords) {
        String imageUrl = imageService.searchImage(keywords);
        
        return ResultUtils.success(imageUrl);
    }

    @Operation(summary = "生成文章（异步）")
    @PostMapping("/generate")
    public BaseResponse<String> generate(@RequestParam String topic, HttpServletRequest request) 
    {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(pipelineService.generateArticle(topic, loginUser.getId()));
    }

    @Operation(summary = "分页查询文章列表（VO）",
            description = "普通用户只能查到自己的文章；管理员可按 userId / status 筛选")
    @PostMapping("/list/page/vo")
    public BaseResponse<Page<ArticleVO>> listArticleVOByPage(
            @RequestBody ArticleQueryRequest articleQueryRequest,
            HttpServletRequest request) {
        ThrowUtils.throwIf(articleQueryRequest == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(articleQueryRequest.getPageSize() <= 0
                        || articleQueryRequest.getPageSize() > 50,
                ErrorCode.PARAMS_ERROR, "每页数量需在 1~50 之间");

        User loginUser = userService.getLoginUser(request);
        Page<Article> articlePage = articleService.listArticleByPage(articleQueryRequest, loginUser);

        // 实体转 VO，Page.map 会保留 pageNumber / pageSize / totalRow
        Page<ArticleVO> articleVOPage = articlePage.map(ArticleVO::objToVo);
        return ResultUtils.success(articleVOPage);
    }

    @Operation(summary = "删除文章（普通用户只能删自己的）")
    @PostMapping("/delete")
    public BaseResponse<Boolean> delete(@RequestBody DeleteRequest deleteRequest,
                                        HttpServletRequest request) {
        ThrowUtils.throwIf(deleteRequest == null || deleteRequest.getId() == null,
                ErrorCode.PARAMS_ERROR, "id 不能为空");
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(articleService.deleteArticle(deleteRequest.getId(), loginUser));
    }

    @Operation(summary = "按任务ID查询文章")
    @GetMapping("/{taskId}")
    public BaseResponse<ArticleVO> getByTaskId(@PathVariable String taskId) {
        Article article = articleService.getByTaskId(taskId);
        return ResultUtils.success(ArticleVO.objToVo(article));
    }

    /**
     * 订阅文章生成事件流。
     * 注意：鉴权失败必须返回 SSE 的 ERROR 帧，不能抛给全局异常处理器，
     * 否则 EventSource 收到 JSON 会一直自动重连。
     */
    @Operation(summary = "订阅文章生成事件流（SSE）")
    @GetMapping(value = "/stream/{taskId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String taskId,
                             HttpServletRequest request,
                             HttpServletResponse response) {
        // 防止 Nginx 等反向代理缓冲 SSE 响应
        response.setHeader("X-Accel-Buffering", "no");

        try {
            User loginUser = userService.getLoginUser(request);
            Article article = articleService.getByTaskId(taskId);
            ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "任务不存在");
            ThrowUtils.throwIf(!loginUser.getId().equals(article.getUserId()),
                    ErrorCode.NO_AUTH_ERROR, "无权查看该任务");

            return sseEmitterManager.createEmitter(taskId);
        } catch (BusinessException e) {
            return sseEmitterManager.errorEmitter(e.getMessage());
        }
    }



}
