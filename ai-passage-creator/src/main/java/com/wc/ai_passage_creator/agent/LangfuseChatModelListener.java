package com.wc.ai_passage_creator.agent;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.model.chat.listener.ChatModelErrorContext;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelRequestContext;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;

/**
 * 把每���模型调用渲染成 Langfuse 的 generation，并记录 prompt / completion 正文。
 *
 * <p>为什么不用官方 {@code ObservationChatModelListener}：它只写 gen_ai.* 元数据
 * （model、usage、provider），不写消息正文，所以 Langfuse 的 Input / Output 一直是 undefined。</p>
 *
 * <p>之所以能被自动挂载：langchain4j 的 OpenAiAutoConfig 用
 * {@code ObjectProvider<ChatModelListener>} 收集容器内所有 ChatModelListener，
 * 同时塞给 OpenAiChatModel 和 OpenAiStreamingChatModel。所以只需声明成 Bean。</p>
 */
@Component
public class LangfuseChatModelListener implements ChatModelListener {

    /** 同一次调用跨 onRequest / onResponse / onError 传递 span 句柄 */
    private static final String SPAN_KEY = LangfuseChatModelListener.class.getName() + ".span";

    /** 单条 observation 的内容上限，超长截断，避免撑爆 span 体积 */
    private static final int MAX_CONTENT_LENGTH = 10_000;

    private static final AttributeKey<List<String>> FINISH_REASONS =
            AttributeKey.stringArrayKey("gen_ai.response.finish_reasons");

    private final OpenTelemetry openTelemetry;

    public LangfuseChatModelListener(OpenTelemetry openTelemetry) {
        this.openTelemetry = openTelemetry;
    }

    @Override
    public void onRequest(ChatModelRequestContext context) {
        ChatRequest request = context.chatRequest();
        String model = request.modelName();

        Span span = openTelemetry.getTracer("langchain4j-openai")
                .spanBuilder("chat " + model)
                .setAttribute("langfuse.observation.type", "generation")
                .setAttribute("langfuse.observation.model.name", model)
                .setAttribute("langfuse.observation.input", truncate(toJson(request.messages())))
                .setAttribute("gen_ai.operation.name", "chat")
                .setAttribute("gen_ai.provider.name", context.modelProvider().name())
                .setAttribute("gen_ai.request.model", model)
                .startSpan();

        if (request.temperature() != null) {
            span.setAttribute("gen_ai.request.temperature", request.temperature());
        }
        if (request.maxOutputTokens() != null) {
            span.setAttribute("gen_ai.request.max_tokens", request.maxOutputTokens().longValue());
        }

        // 交给 onResponse / onError 收尾
        context.attributes().put(SPAN_KEY, span);
    }

    @Override
    public void onResponse(ChatModelResponseContext context) {
        Span span = spanOf(context.attributes());
        if (span == null) {
            return;
        }
        ChatResponse response = context.chatResponse();
        if (response == null) {
            span.end();
            return;
        }

        span.setAttribute("langfuse.observation.output", truncate(textOf(response)));
        if (response.modelName() != null) {
            span.setAttribute("gen_ai.response.model", response.modelName());
        }
        if (response.finishReason() != null) {
            span.setAttribute(FINISH_REASONS, List.of(response.finishReason().name()));
        }
        TokenUsage usage = response.tokenUsage();
        if (usage != null) {
            if (usage.inputTokenCount() != null) {
                span.setAttribute("gen_ai.usage.input_tokens", usage.inputTokenCount().longValue());
            }
            if (usage.outputTokenCount() != null) {
                span.setAttribute("gen_ai.usage.output_tokens", usage.outputTokenCount().longValue());
            }
        }
        span.end();
    }

    @Override
    public void onError(ChatModelErrorContext context) {
        Span span = spanOf(context.attributes());
        if (span == null) {
            return;
        }
        Throwable error = context.error();
        span.setAttribute("langfuse.observation.level", "ERROR");
        span.recordException(error);
        span.setStatus(StatusCode.ERROR, error == null ? "unknown" : String.valueOf(error.getMessage()));
        span.end();
    }

    private static Span spanOf(Map<Object, Object> attributes) {
        Object value = attributes.get(SPAN_KEY);
        return value instanceof Span span ? span : null;
    }

    private static String textOf(ChatResponse response) {
        if (response.aiMessage() == null || response.aiMessage().text() == null) {
            return "";
        }
        return response.aiMessage().text();
    }

    private static String toJson(List<ChatMessage> messages) {
        try {
            return ChatMessageSerializer.messagesToJson(messages);
        } catch (Exception e) {
            // 含图片等无法序列化的内容时降级，绝不能让埋点影响主流程
            return String.valueOf(messages);
        }
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= MAX_CONTENT_LENGTH
                ? text
                : text.substring(0, MAX_CONTENT_LENGTH) + "...[truncated]";
    }
}
