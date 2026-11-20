package com.wc.ai_passage_creator.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 大纲流式智能体。
 *
 * <p>结构化输出（POJO）不支持流式，所以这里让模型输出 Markdown 大纲，
 * 逐 token 推给前端，流结束后再由 {@code ArticlePipelineService} 解析成
 * {@code ArticleState.OutlineResult} 落库。</p>
 */
public interface OutlineStreamAgent {

    @SystemMessage(fromResource = "prompt/agent2_outline_stream_prompt.txt")
    @UserMessage("主标题：{{mainTitle}}，副标题：{{subTitle}}\n文章风格：{{styleGuide}}")
    TokenStream generateOutline(@V("mainTitle") String mainTitle,
                                @V("subTitle") String subTitle,
                                @V("styleGuide") String styleGuide);
}
