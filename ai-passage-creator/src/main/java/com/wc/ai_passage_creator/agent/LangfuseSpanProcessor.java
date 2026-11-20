package com.wc.ai_passage_creator.agent;

import org.springframework.stereotype.Component;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;

/**
 * 给每个 span 补上 Langfuse 的业务维度。
 *
 * <p>Langfuse 现在越来越多地按"单条 observation"做过滤，
 * 所以 sessionId / userId 要出现在每个 span 上，而不是只放在根 span。</p>
 */
@Component
public class LangfuseSpanProcessor implements SpanProcessor {

    /** Micrometer/OTel GenAI 语义约定的属性，用来识别"这是一次模型调用" */
    private static final AttributeKey<String> GEN_AI_OPERATION_NAME =
            AttributeKey.stringKey("gen_ai.operation.name");

    /**
     * Langfuse 只有 type=generation 的 observation 才会消费 usage / cost / input / output。
     * 不标这个，Token 会一直显示 0，标记后才会按 generation 渲染。
     */
    private static final AttributeKey<String> LANGFUSE_OBSERVATION_TYPE =
            AttributeKey.stringKey("langfuse.observation.type");

    @Override
    public void onStart(Context parentContext, ReadWriteSpan span) {
        // 必须放在最前面：即使没有业务 session 上下文，模型调用也要被识别为 generation
        if ("chat".equals(span.getAttribute(GEN_AI_OPERATION_NAME)) || span.getName().startsWith("chat")) {
            span.setAttribute(LANGFUSE_OBSERVATION_TYPE, "generation");
        }

        LangfuseSession.Data data = LangfuseSession.current();
        if (data == null) {
            return;
        }
        span.setAttribute("langfuse.session.id", data.taskId());
        span.setAttribute("langfuse.trace.name", data.traceName());
        span.setAttribute("langfuse.observation.metadata.phase", data.phase());
        if (data.userId() != null) {
            span.setAttribute("langfuse.user.id", String.valueOf(data.userId()));
        }
        if (!data.tags().isEmpty()) {
            span.setAttribute(AttributeKey.stringArrayKey("langfuse.trace.tags"), data.tags());
        }
    }

    @Override
    public void onEnd(ReadableSpan span) {
        // 不需要处理
    }

    @Override
    public boolean isStartRequired() {
        return true;
    }

    @Override
    public boolean isEndRequired() {
        return false;
    }
}
