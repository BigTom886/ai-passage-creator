package com.wc.ai_passage_creator.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.model.vo.ArticleFullVO;
import com.wc.ai_passage_creator.model.vo.ArticleVO;
import com.wc.ai_passage_creator.service.ArticleService;
import com.wc.ai_passage_creator.service.ImageService;
import com.wc.ai_passage_creator.service.SseEmitterManager;
import com.wc.ai_passage_creator.service.UserService;
import com.wc.ai_passage_creator.service.impl.ArticlePdfService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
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
    private final ArticlePdfService articlePdfService;
    private final UserService userService;
    private final SseEmitterManager sseEmitterManager;

    public ArticleController(TitleAgent titleAgent, OutlineAgent outlineAgent, ContentAgent contentAgent,
                    ImageAnalysisAgent imageAnalysisAgent,ImageService imageService
                ,ArticlePipelineService pipelineService,ArticleService articleService
                ,ArticlePdfService articlePdfService
                ,UserService userService,SseEmitterManager sseEmitterManager)
                {
                this.titleAgent = titleAgent;
                this.outlineAgent = outlineAgent;
                this.contentAgent = contentAgent;
                this.imageAnalysisAgent = imageAnalysisAgent;
                this.imageService = imageService;
                this.pipelineService = pipelineService;
                this.articleService = articleService;
                this.articlePdfService = articlePdfService;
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
        String imageUrl = imageService.getImageUrl(
                ImageRequest.builder().keywords(keywords).build());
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
            description = "普通用户只能查到自己的文章；管理员可按 userId / status 筛选；searchKey 同时对 topic 和 mainTitle 做模糊匹配")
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

    @Operation(summary = "查看完整文章（按需合成 Markdown）",
            description = "封面在最前，配图插入对应章节末尾；生成流水线不再提前合成")
    @GetMapping("/{taskId}/full")
    public BaseResponse<ArticleFullVO> getFullArticle(@PathVariable String taskId,
                                                      HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Article article = articleService.getByTaskId(taskId);
        ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

        boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
        ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()),
                ErrorCode.NO_AUTH_ERROR, "无权查看该文章");
        ThrowUtils.throwIf(!"COMPLETED".equals(article.getStatus()),
                ErrorCode.OPERATION_ERROR, "文章尚未生成完成");

        String fullContent = articleService.composeFullContent(article);
        return ResultUtils.success(new ArticleFullVO(
                article.getMainTitle(), article.getSubTitle(), fullContent));
    }

    @Operation(summary = "导出文章 PDF（先出下载条目，再渲染）",
            description = "响应头先提交，浏览器立刻出现下载条目；普通用户只能导出自己的文章")
    @GetMapping("/{taskId}/export/pdf")
    public void exportPdf(@PathVariable String taskId,
                          HttpServletRequest request,
                          HttpServletResponse response) {
        Article article = loadExportableArticle(taskId, request);

        String fullContent = articleService.composeFullContent(article);
        String filename = buildPdfFileName(article);

        try {
            // 先把响应头刷出去：浏览器此时就会显示下载条目，
            // 后面的渲染（含拉取配图）耗时就都体现在下载状态里
            response.setContentType(MediaType.APPLICATION_PDF_VALUE);
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment()
                            .filename(filename, StandardCharsets.UTF_8)
                            .build()
                            .toString());
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.flushBuffer();

            articlePdfService.renderTo(article.getMainTitle(), article.getSubTitle(),
                    fullContent, response.getOutputStream());
            response.flushBuffer();
        } catch (Exception e) {
            // 响应头已经提交，无法再返回 JSON 错误，只能中断这次下载
            log.error("导出文章 PDF 失败：taskId={}", taskId, e);
        }
    }

    /** 导出/查看前的统一校验：文章存在、有权限、且已生成完成 */
    private Article loadExportableArticle(String taskId, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        Article article = articleService.getByTaskId(taskId);
        ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

        boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
        ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()),
                ErrorCode.NO_AUTH_ERROR, "无权导出该文章");
        ThrowUtils.throwIf(!"COMPLETED".equals(article.getStatus()),
                ErrorCode.OPERATION_ERROR, "文章尚未生成完成");
        return article;
    }

    /** 导出文件名：优先主标题，其次选题，并清掉文件系统不接受的字符 */
    private String buildPdfFileName(Article article) {
        String raw = StrUtil.blankToDefault(article.getMainTitle(), article.getTopic());
        String name = StrUtil.blankToDefault(raw, "未命名文章")
                .replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        if (name.length() > 60) {
            name = name.substring(0, 60);
        }
        return (name.isEmpty() ? "未命名文章" : name) + ".pdf";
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
