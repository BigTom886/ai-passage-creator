package com.wc.ai_passage_creator.agent;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public interface ContentAgent {

    @SystemMessage (fromResource = "prompt/agent3_content_prompt.txt")
    @UserMessage("主标题：{{mainTitle}}，副标题：{{subTitle}}，大纲：{{outline}}\n文章风格：{{styleGuide}}")
    String generateContent(@V("mainTitle") String mainTitle,
                           @V("subTitle") String subTitle,
                           @V("outline") String outline,
                           @V("styleGuide") String styleGuide);
}
