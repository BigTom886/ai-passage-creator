package com.wc.ai_passage_creator.agent;

import com.wc.ai_passage_creator.model.dto.ArticleState;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public interface TitleAgent
{
    @SystemMessage(fromResource = "prompt/agent1_title_prompt.txt")
    @UserMessage("选题：{{topic}}\n文章风格：{{styleGuide}}")
    ArticleState.TitleResult generateTitle(@V("topic") String topic,
                                           @V("styleGuide") String styleGuide);
}

/**
@SystemMessage(fromResource=...) 从 classpath 读提示词文件
@UserMessage("选题：{{topic}}") 拼用户消息,{{topic}} 会被下面 @V 标的值替换
@V("topic") 把方法参数绑定到同名占位符
 */
