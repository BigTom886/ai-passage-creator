package com.wc.ai_passage_creator.agent;

import com.wc.ai_passage_creator.model.dto.ArticleState;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public interface ImageAnalysisAgent {
    @SystemMessage(fromResource = "prompt/agent4_image_prompt.txt")
    @UserMessage("""
                 主标题：{{mainTitle}} 
                 正文：{{content}}
                 文章风格：{{styleGuide}}
                 可用配图方式：{{imageSourceGuide}}
                 """)
    ArticleState.ImagePlan analyzeImages(@V("mainTitle") String mainTitle,
                                         @V("content") String content,
                                         @V("styleGuide") String styleGuide,
                                         @V("imageSourceGuide") String imageSourceGuide);
}
