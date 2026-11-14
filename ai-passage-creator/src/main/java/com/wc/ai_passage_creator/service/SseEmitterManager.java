package com.wc.ai_passage_creator.service;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.wc.ai_passage_creator.constant.ArticleConstant;

import lombok.extern.slf4j.Slf4j;

/**
 * SSE 连接管理器（教学版）。
 *
 * <p>只做一件事：按 taskId 保存一条 SSE 连接，流水线生成过程中往这条连接里写消息。</p>
 *
 * <p>工作流程：</p>
 * <pre>
 * 1. 前端 POST /article/generate 拿到 taskId
 * 2. 前端 GET  /article/stream/{taskId} 订阅
 * 3. Controller 调用 createEmitter 建连接，放进 emitterMap
 * 4. 流水线线程调用 send 推消息
 * 5. 流水线结束调用 complete 关闭连接
 * </pre>
 *
 * <p>注意：这里没有历史回放。如果 send 的时候前端还没连上，这条消息会被丢弃。
 * 因为每个阶段的事件都是模型调用结束之后才发，而订阅通常几十毫秒就建好了，
 * 实际只会丢掉最开始的一条进度提示，不影响正文流式输出。</p>
 */
@Slf4j
@Component
public class SseEmitterManager {

    /**
     * taskId -> SSE 连接。
     * 用 ConcurrentHashMap 是因为流水线线程和 Tomcat 线程都会访问它。
     */
    private final Map<String, SseEmitter> emitterMap = new ConcurrentHashMap<>();

    /**
     * 创建并保存一条 SSE 连接。
     * Controller 返回 SseEmitter 后，Spring MVC 会把请求切到异步模式，
     * 不会一直占着 Tomcat 线程。
     */
    public SseEmitter createEmitter(String taskId) {
        SseEmitter emitter = new SseEmitter(ArticleConstant.SSE_TIMEOUT_MS);

        // 连接超时：浏览器迟迟不接收，30 分钟后自动断开
        emitter.onTimeout(() -> {
            log.warn("SSE 连接超时, taskId={}", taskId);
            emitterMap.remove(taskId, emitter);
        });

        // 连接正常结束（服务端 complete 或客户端关闭）
        emitter.onCompletion(() -> {
            log.info("SSE 连接完成, taskId={}", taskId);
            emitterMap.remove(taskId, emitter);
        });

        // 连接异常
        emitter.onError(error -> {
            log.warn("SSE 连接错误, taskId={}", taskId, error);
            emitterMap.remove(taskId, emitter);
        });

        emitterMap.put(taskId, emitter);
        log.info("SSE 连接已创建, taskId={}", taskId);
        return emitter;
    }

    /**
     * 发送一条消息，格式为 "TYPE:内容"，例如：
     * AGENT3_STREAMING:正在生成的一段文字
     *
     * @param taskId  任务 ID
     * @param message 消息内容
     */
    public void send(String taskId, String message) {
        SseEmitter emitter = emitterMap.get(taskId);
        if (emitter == null) {
            // 前端还没订阅，或已经断开，这条消息直接丢弃
            log.debug("SSE 连接不存在，消息丢弃, taskId={}", taskId);
            return;
        }

        try {
            emitter.send(SseEmitter.event()
                    .data(message)
                    .reconnectTime(ArticleConstant.SSE_RECONNECT_TIME_MS));
        } catch (IOException | IllegalStateException e) {
            // IOException：客户端断开；IllegalStateException：连接已经完成
            log.warn("SSE 消息发送失败, taskId={}", taskId, e);
            emitterMap.remove(taskId, emitter);
        }
    }

    /**
     * 正常结束：关闭连接并从 map 移除。
     * 前端收到 complete 之后连接就断了，不会自动重连。
     */
    public void complete(String taskId) {
        SseEmitter emitter = emitterMap.remove(taskId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.complete();
            log.info("SSE 连接已完成, taskId={}", taskId);
        } catch (Exception e) {
            log.warn("SSE 连接完成失败, taskId={}", taskId, e);
        }
    }

    /**
     * 鉴权失败、任务不存在等场景：返回一条只包含 ERROR 消息的连接。
     *
     * <p>不能直接抛 BusinessException，因为全局异常处理器会返回 JSON，
     * 浏览器 EventSource 收到非 text/event-stream 会一直自动重连。</p>
     */
    public SseEmitter errorEmitter(String message) {
        SseEmitter emitter = new SseEmitter(ArticleConstant.SSE_TIMEOUT_MS);
        try {
            emitter.send(SseEmitter.event().data("ERROR:" + message));
            emitter.complete();
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }
}
