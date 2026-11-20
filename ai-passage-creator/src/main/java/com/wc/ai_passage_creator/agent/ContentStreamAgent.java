package com.wc.ai_passage_creator.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 正文流式智能体：与 ContentAgent 共用同一份提示词，区别是返回 TokenStream。
 * 结构化输出（POJO）不支持流式，所以只有正文这一个纯文本智能体做流式。
 */
public interface ContentStreamAgent {

    @SystemMessage(fromResource = "prompt/agent3_content_prompt.txt")
    @UserMessage("主标题：{{mainTitle}}，副标题：{{subTitle}}，大纲：{{outline}}\n文章风格：{{styleGuide}}")
    TokenStream generateContent(@V("mainTitle") String mainTitle,
                                @V("subTitle") String subTitle,
                                @V("outline") String outline,
                                @V("styleGuide") String styleGuide);
}
