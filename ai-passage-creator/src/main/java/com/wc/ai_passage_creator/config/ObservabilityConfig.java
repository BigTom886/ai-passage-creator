package com.wc.ai_passage_creator.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.util.AntPathMatcher;

import io.micrometer.observation.ObservationPredicate;

/**
 * 可观测性配置。
 *
 * <p>chat 调用的 span 由 {@code LangfuseChatModelListener} 自己创建（需要写入
 * prompt / completion 正文，官方的 ObservationChatModelListener 不提供），
 * 这里不要再声明 ObservationChatModelListener，否则每次调用会产生两个 chat span。</p>
 */
@Configuration
public class ObservabilityConfig {

    /**
     * 噪声请求过滤器：命中 ignore-uris 的 HTTP 请求不会创建 observation，
     * 因此既不会产生 span 上报到 Langfuse，也不会产生 http.server.requests 指标。
     *
     * <p>注意只拦截 ServerRequestObservationContext，模型调用（chat）的 observation
     * 不是这个类型，不受影响。</p>
     */
    @Bean
    public ObservationPredicate noiseRequestObservationPredicate(
            @Value("${observability.tracing.ignore-uris:/health,/actuator/**,/user/get/login}") String[] ignoreUris) {
        AntPathMatcher matcher = new AntPathMatcher();
        return (name, context) -> {
            if (!(context instanceof ServerRequestObservationContext serverContext)) {
                return true;
            }
            String uri = serverContext.getCarrier().getRequestURI();
            if (uri == null) {
                return true;
            }
            for (String pattern : ignoreUris) {
                String trimmed = pattern.trim();
                if (!trimmed.isEmpty() && matcher.match(trimmed, uri)) {
                    return false;
                }
            }
            return true;
        };
    }
}

