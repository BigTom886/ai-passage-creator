package com.wc.ai_passage_creator.controller;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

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
import com.wc.ai_passage_creator.agent.TitleAgent;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.DeleteRequest;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.model.dto.ArticleQueryRequest;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ContentConfirmRequest;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.dto.OutlineConfirmRequest;
import com.wc.ai_passage_creator.model.dto.TitleConfirmRequest;
import com.wc.ai_passage_creator.model.entity.Article;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.ArticleStyleEnum;
import com.wc.ai_passage_creator.model.enums.PipelinePhaseEnum;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.model.vo.ArticleFullVO;
import com.wc.ai_passage_creator.model.vo.ArticleQuotaVO;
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

@Slf4j @Tag(name = "文章生成") @RestController @RequestMapping("/article")
public class ArticleController
{

        private final TitleAgent titleAgent;
        private final ImageService imageService;
        private final ArticlePipelineService pipelineService;
        private final ArticleService articleService;
        private final ArticlePdfService articlePdfService;
        private final UserService userService;
        private final SseEmitterManager sseEmitterManager;

        public ArticleController(TitleAgent titleAgent, ImageService imageService,
                        ArticlePipelineService pipelineService, ArticleService articleService,
                        ArticlePdfService articlePdfService, UserService userService,
                        SseEmitterManager sseEmitterManager)
        {
                this.titleAgent = titleAgent;
                this.imageService = imageService;
                this.pipelineService = pipelineService;
                this.articleService = articleService;
                this.articlePdfService = articlePdfService;
                this.userService = userService;
                this.sseEmitterManager = sseEmitterManager;
        }

        @Operation(summary = "智能体1：生成标题（临时验证接口）") @GetMapping("/title")
        public BaseResponse<ArticleState.TitleResult> title(@RequestParam String topic,
                        @RequestParam(required = false) String style)
        {
                return ResultUtils.success(titleAgent.generateTitle(topic, styleGuide(style)));
        }

        /**
         * 自测接口的风格指南：非法或为空时取默认风格
         */
        private String styleGuide(String style)
        {
                return ArticleStyleEnum.resolve(style).getPromptGuide();
        }

        @Operation(summary = "配图链路自测：搜索并返回图片地址") @GetMapping("/image-test")
        public BaseResponse<String> imageTest(@RequestParam String keywords)
        {
                String imageUrl = imageService.getImageUrl(ImageRequest.builder().keywords(keywords).build());
                return ResultUtils.success(imageUrl);
        }

        @Operation(summary = "获取可选的文章风格") @GetMapping("/styles")
        public BaseResponse<List<Map<String, String>>> listStyles()
        {
                List<Map<String, String>> styles = Arrays.stream(ArticleStyleEnum.values())
                                .map(style -> Map.of("value", style.getValue(), "text", style.getText())).toList();
                return ResultUtils.success(styles);
        }

        @Operation(summary = "生成文章（异步）", description = "style 可选，缺省使用教育风格；imageSources 为逗号分隔的配图方式；非会员每天限 10 篇，且不能使用表情包 / SVG 配图") @PostMapping("/generate")
        public BaseResponse<String> generate(@RequestParam String topic, @RequestParam(required = false) String style,
                        @RequestParam(required = false) String imageSources, HttpServletRequest request)
        {
                ThrowUtils.throwIf(StrUtil.isBlank(topic), ErrorCode.PARAMS_ERROR, "选题不能为空");
                ThrowUtils.throwIf(!ArticleStyleEnum.isValid(style), ErrorCode.PARAMS_ERROR, "不支持的文章风格");
                User loginUser = userService.getLoginUser(request);
                return ResultUtils.success(
                                pipelineService.generateArticle(topic, style, imageSources, loginUser));
        }

        @Operation(summary = "查询当前用户今日创作配额", description = "非会员每天 10 篇；会员 / 管理员不限次数") @GetMapping("/quota")
        public BaseResponse<ArticleQuotaVO> getQuota(HttpServletRequest request)
        {
                User loginUser = userService.getLoginUser(request);
                return ResultUtils.success(articleService.getQuota(loginUser));
        }

        @Operation(summary = "分页查询文章列表（VO）", description = "普通用户只能查到自己的文章；管理员可按 userId / status 筛选；searchKey 同时对 topic 和 mainTitle 做模糊匹配") @PostMapping("/list/page/vo")
        public BaseResponse<Page<ArticleVO>> listArticleVOByPage(@RequestBody ArticleQueryRequest articleQueryRequest,
                        HttpServletRequest request)
        {
                ThrowUtils.throwIf(articleQueryRequest == null, ErrorCode.PARAMS_ERROR);
                ThrowUtils.throwIf(articleQueryRequest.getPageSize() <= 0 || articleQueryRequest.getPageSize() > 50,
                                ErrorCode.PARAMS_ERROR, "每页数量需在 1~50 之间");

                User loginUser = userService.getLoginUser(request);
                Page<Article> articlePage = articleService.listArticleByPage(articleQueryRequest, loginUser);

                // 实体转 VO，Page.map 会保留 pageNumber / pageSize / totalRow
                Page<ArticleVO> articleVOPage = articlePage.map(ArticleVO::objToVo);
                return ResultUtils.success(articleVOPage);
        }

        @Operation(summary = "删除文章（普通用户只能删自己的）") @PostMapping("/delete")
        public BaseResponse<Boolean> delete(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request)
        {
                ThrowUtils.throwIf(deleteRequest == null || deleteRequest.getId() == null, ErrorCode.PARAMS_ERROR,
                                "id 不能为空");
                User loginUser = userService.getLoginUser(request);
                return ResultUtils.success(articleService.deleteArticle(deleteRequest.getId(), loginUser));
        }

        @Operation(summary = "按任务ID查询文章") @GetMapping("/{taskId}")
        public BaseResponse<ArticleVO> getByTaskId(@PathVariable String taskId)
        {
                Article article = articleService.getByTaskId(taskId);
                return ResultUtils.success(ArticleVO.objToVo(article));
        }

        @Operation(summary = "查看完整文章（按需合成 Markdown）", description = "封面在最前，配图插入对应章节末尾；生成流水线不再提前合成") @GetMapping("/{taskId}/full")
        public BaseResponse<ArticleFullVO> getFullArticle(@PathVariable String taskId, HttpServletRequest request)
        {
                User loginUser = userService.getLoginUser(request);
                Article article = articleService.getByTaskId(taskId);
                ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

                boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
                ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()), ErrorCode.NO_AUTH_ERROR,
                                "无权查看该文章");
                ThrowUtils.throwIf(!"COMPLETED".equals(article.getStatus()), ErrorCode.OPERATION_ERROR, "文章尚未生成完成");

                String fullContent = articleService.composeFullContent(article);
                return ResultUtils
                                .success(new ArticleFullVO(article.getMainTitle(), article.getSubTitle(), fullContent));
        }

        @Operation(summary = "导出文章 PDF（先出下载条目，再渲染）", description = "响应头先提交，浏览器立刻出现下载条目；普通用户只能导出自己的文章") @GetMapping("/{taskId}/export/pdf")
        public void exportPdf(@PathVariable String taskId, HttpServletRequest request, HttpServletResponse response)
        {
                Article article = loadExportableArticle(taskId, request);

                String fullContent = articleService.composeFullContent(article);
                String filename = buildPdfFileName(article);

                try
                {
                        // 先把响应头刷出去：浏览器此时就会显示下载条目，
                        // 后面的渲染（含拉取配图）耗时就都体现在下载状态里
                        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
                        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                                        .filename(filename, StandardCharsets.UTF_8).build().toString());
                        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                        response.flushBuffer();

                        articlePdfService.renderTo(article.getMainTitle(), article.getSubTitle(), fullContent,
                                        response.getOutputStream());
                        response.flushBuffer();
                } catch (Exception e)
                {
                        // 响应头已经提交，无法再返回 JSON 错误，只能中断这次下载
                        log.error("导出文章 PDF 失败：taskId={}", taskId, e);
                }
        }

        /** 导出/查看前的统一校验：文章存在、有权限、且已生成完成 */
        private Article loadExportableArticle(String taskId, HttpServletRequest request)
        {
                User loginUser = userService.getLoginUser(request);
                Article article = articleService.getByTaskId(taskId);
                ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");

                boolean isAdmin = UserRoleEnum.ADMIN.getValue().equals(loginUser.getUserRole());
                ThrowUtils.throwIf(!isAdmin && !loginUser.getId().equals(article.getUserId()), ErrorCode.NO_AUTH_ERROR,
                                "无权导出该文章");
                ThrowUtils.throwIf(!"COMPLETED".equals(article.getStatus()), ErrorCode.OPERATION_ERROR, "文章尚未生成完成");
                return article;
        }

        /** 导出文件名：优先主标题，其次选题，并清掉文件系统不接受的字符 */
        private String buildPdfFileName(Article article)
        {
                String raw = StrUtil.blankToDefault(article.getMainTitle(), article.getTopic());
                String name = StrUtil.blankToDefault(raw, "未命名文章").replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", " ")
                                .replaceAll("\\s+", " ").trim();
                if (name.length() > 60)
                {
                        name = name.substring(0, 60);
                }
                return (name.isEmpty() ? "未命名文章" : name) + ".pdf";
        }

        /**
         * 订阅文章生成事件流。 注意：鉴权失败必须返回 SSE 的 ERROR 帧，不能抛给全局异常处理器， 否则 EventSource 收到 JSON
         * 会一直自动重连。
         */
        @Operation(summary = "订阅文章生成事件流（SSE）") @GetMapping(value = "/stream/{taskId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
        public SseEmitter stream(@PathVariable String taskId, HttpServletRequest request, HttpServletResponse response)
        {
                // 防止 Nginx 等反向代理缓冲 SSE 响应
                response.setHeader("X-Accel-Buffering", "no");

                try
                {
                        User loginUser = userService.getLoginUser(request);
                        Article article = articleService.getByTaskId(taskId);
                        ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "任务不存在");
                        ThrowUtils.throwIf(!loginUser.getId().equals(article.getUserId()), ErrorCode.NO_AUTH_ERROR,
                                        "无权查看该任务");

                        return sseEmitterManager.createEmitter(taskId);
                } catch (BusinessException e)
                {
                        return sseEmitterManager.errorEmitter(e.getMessage());
                }
        }

        @Operation(summary = "人工确认标题（可修改），随后生成大纲") @PostMapping("/{taskId}/title/confirm")
        public BaseResponse<ArticleVO> confirmTitle(@PathVariable String taskId, @RequestBody TitleConfirmRequest req,
                        HttpServletRequest request)
        {
                ThrowUtils.throwIf(req == null || StrUtil.isBlank(req.getMainTitle()), ErrorCode.PARAMS_ERROR,
                                "主标题不能为空");
                Article article = loadWaitingArticle(taskId, PipelinePhaseEnum.WAIT_TITLE, request);

                pipelineService.confirmTitle(article, req.getMainTitle().trim(),
                                StrUtil.trimToEmpty(req.getSubTitle()));
                return ResultUtils.success(ArticleVO.objToVo(articleService.getByTaskId(taskId)));
        }

        @Operation(summary = "人工确认大纲（可修改），随后生成正文") @PostMapping("/{taskId}/outline/confirm")
        public BaseResponse<ArticleVO> confirmOutline(@PathVariable String taskId,
                        @RequestBody OutlineConfirmRequest req, HttpServletRequest request)
        {
                ThrowUtils.throwIf(req == null || req.getSections() == null, ErrorCode.PARAMS_ERROR, "大纲不能为空");
                Article article = loadWaitingArticle(taskId, PipelinePhaseEnum.WAIT_OUTLINE, request);

                pipelineService.confirmOutline(article, req.getSections());
                return ResultUtils.success(ArticleVO.objToVo(articleService.getByTaskId(taskId)));
        }

        @Operation(summary = "人工确认正文（可修改），随后生成配图并完成") @PostMapping("/{taskId}/content/confirm")
        public BaseResponse<ArticleVO> confirmContent(@PathVariable String taskId,
                        @RequestBody ContentConfirmRequest req, HttpServletRequest request)
        {
                ThrowUtils.throwIf(req == null || StrUtil.isBlank(req.getContent()), ErrorCode.PARAMS_ERROR, "正文不能为空");
                Article article = loadWaitingArticle(taskId, PipelinePhaseEnum.WAIT_CONTENT, request);

                pipelineService.confirmContent(article, req.getContent());
                return ResultUtils.success(ArticleVO.objToVo(articleService.getByTaskId(taskId)));
        }

        /**
         * 人工确认前的统一校验：存在、属于自己、且正停在该阶段。 阶段校验放在这里，配合 service 层的条件更新形成双保险。
         */
        private Article loadWaitingArticle(String taskId, PipelinePhaseEnum expected, HttpServletRequest request)
        {
                User loginUser = userService.getLoginUser(request);
                Article article = articleService.getByTaskId(taskId);
                ThrowUtils.throwIf(article == null, ErrorCode.NOT_FOUND_ERROR, "文章不存在");
                ThrowUtils.throwIf(!loginUser.getId().equals(article.getUserId()), ErrorCode.NO_AUTH_ERROR, "无权操作该文章");
                ThrowUtils.throwIf(!expected.name().equals(article.getPhase()), ErrorCode.OPERATION_ERROR,
                                "当前阶段不支持该操作，请刷新页面");
                return article;
        }

}
