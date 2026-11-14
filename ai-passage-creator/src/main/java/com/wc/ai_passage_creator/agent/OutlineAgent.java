package com.wc.ai_passage_creator.agent;

import com.wc.ai_passage_creator.model.dto.ArticleState;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public interface OutlineAgent {


    @SystemMessage (fromResource = "prompt/agent2_outline_prompt.txt")
    @UserMessage("主标题：{{mainTitle}}，副标题：{{subTitle}}")
    ArticleState.OutlineResult generateOutline(@V("mainTitle") String mainTiltle, @V("subTitle") String subTitle);
}
