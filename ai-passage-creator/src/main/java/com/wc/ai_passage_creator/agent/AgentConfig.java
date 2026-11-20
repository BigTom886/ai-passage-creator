package com.wc.ai_passage_creator.agent;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.service.AiServices;

@Configuration
public class AgentConfig {


    //标题生成智能体AI
    @Bean 
    public TitleAgent titleAgent(OpenAiChatModel chatModel)
    {
        return AiServices.
            builder(TitleAgent.class).
            chatModel(chatModel).
            build();
    }


    // 大纲流式智能体（输出 Markdown，流结束后解析成 POJO）
    @Bean
    public OutlineStreamAgent outlineStreamAgent(OpenAiStreamingChatModel streamingChatModel)
    {
        return AiServices.
            builder(OutlineStreamAgent.class).
            streamingChatModel(streamingChatModel).
            build();
    }

    //  内容生成智能体AI
    @Bean
    public ContentAgent contentAgent(OpenAiChatModel chatModel) {
    return AiServices.builder(ContentAgent.class)
            .chatModel(chatModel)
            .build();
    }

    //  正文流式智能体AI（与 ContentAgent 共用提示词，逐 token 返回）
    @Bean
    public ContentStreamAgent contentStreamAgent(OpenAiStreamingChatModel streamingChatModel) {
        return AiServices.builder(ContentStreamAgent.class)
                .streamingChatModel(streamingChatModel)
                .build();
    }

    //图片需求分析
    @Bean
    public ImageAnalysisAgent imageAnalysisAgent(OpenAiChatModel chatModel) {
    return AiServices.builder(ImageAnalysisAgent.class)
            .chatModel(chatModel)
            .build();
    }


}
