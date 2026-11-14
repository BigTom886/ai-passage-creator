package com.wc.ai_passage_creator.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wc.ai_passage_creator.agent.ContentAgent;
import com.wc.ai_passage_creator.agent.ImageAnalysisAgent;
import com.wc.ai_passage_creator.agent.OutlineAgent;
import com.wc.ai_passage_creator.agent.TitleAgent;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.service.impl.PexelsService;

import cn.hutool.json.JSONUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name="文章生成")
@RestController 
@RequestMapping("/article")
public class ArticleController {

    private final TitleAgent titleAgent;
    private final OutlineAgent outlineAgent;
    private final ContentAgent contentAgent;
    private final ImageAnalysisAgent imageAnalysisAgent;
    private final PexelsService pexelsService;

    public ArticleController(TitleAgent titleAgent, OutlineAgent outlineAgent, ContentAgent contentAgent, 
                    ImageAnalysisAgent imageAnalysisAgent,PexelsService pexelsService){
        this.titleAgent = titleAgent;
        this.outlineAgent = outlineAgent;
        this.contentAgent = contentAgent;
        this.imageAnalysisAgent = imageAnalysisAgent;
        this.pexelsService = pexelsService;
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
        String imageUrl = pexelsService.searchImage(keywords);
        
        return ResultUtils.success(imageUrl);
    }


}
