package com.wc.ai_passage_creator.agent;

import com.wc.ai_passage_creator.service.impl.PexelsService;

import jakarta.annotation.Resource;

public class ArticlePipelineService {

    @Resource 
    private  TitleAgent titleAgent; // 标题智能体
    
    @Resource 
    private  OutlineAgent outlineAgent; //  大纲智能体

    @Resource 
    private  ContentAgent contentAgent; //  正文智能体

    @Resource 
    private  ImageAnalysisAgent imageAnalysisAgent; //  图片分析智能体

    private ImageAgentService imageAgentService; //  图片搜索智能体（其实没有调用大模型）
    
    /**
     * 同步跑完流水线，返回taskID
     */
}
