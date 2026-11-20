package com.wc.ai_passage_creator.agent;


import java.util.List;
import java.util.function.Supplier;

/**
 * 阶段开始时把业务上下文放进 ThreadLocal，
 * 由 LangfuseSpanProcessor 在每个 span 创建时读出来打成属性。
 *
 * <p>为什么 ThreadLocal 够用：ChatModelListener 的 onRequest 与我们发起调用的线程是同一个
 * （同步调用和流式调用的 chat() 发起都在调用方线程），
 * 而 OTel 的 SpanProcessor.onStart 也在这个线程上执行。</p>
 */
public final class LangfuseSession {

    private LangfuseSession() {
    }

    public record Data(String taskId,
                       Long userId,
                       String phase,
                       String traceName,
                       List<String> tags) {
    }

    private static final ThreadLocal<Data> CURRENT = new ThreadLocal<>();

    public static Data current() {
        return CURRENT.get();
    }

    /**
     * 在这个作用域内产生的所有 span 都会带上 sessionId / userId / phase。
     */
    public static <T> T run(String taskId, Long userId, String phase,
                            String traceName, Supplier<T> body) {
        Data previous = CURRENT.get();
        CURRENT.set(new Data(taskId, userId, phase, traceName, List.of(phase)));
        try {
            return body.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }
}
