package com.wc.ai_passage_creator.controller;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.wc.ai_passage_creator.service.PaymentService;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * Stripe Webhook 控制器
 *
 * <p>
 * 该接口不能加登录鉴权（Stripe 不会携带用户 token），安全性完全依赖签名校验。
 * 返回值必须是 2xx，否则 Stripe 会按重试策略重复投递。
 */
@RestController
@RequestMapping("/webhook")
@Slf4j
@Hidden
public class StripeWebhookController {

    /**
     * Checkout Session 支付完成
     */
    private static final String EVENT_CHECKOUT_COMPLETED = "checkout.session.completed";

    /**
     * 异步支付方式最终支付成功
     */
    private static final String EVENT_ASYNC_PAYMENT_SUCCEEDED = "checkout.session.async_payment_succeeded";

    /**
     * 支付状态：已支付
     */
    private static final String PAYMENT_STATUS_PAID = "paid";

    @Resource
    private PaymentService paymentService;

    /**
     * 处理 Stripe Webhook 回调
     */
    @PostMapping("/stripe")
    public ResponseEntity<String> handleStripeWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String sigHeader) {
        if (sigHeader == null || sigHeader.isBlank()) {
            log.warn("Stripe Webhook 缺少 Stripe-Signature 请求头");
            return ResponseEntity.badRequest().body("missing signature");
        }

        // 验证 Webhook 签名
        Event event;
        try {
            event = paymentService.constructEvent(payload, sigHeader);
        } catch (SignatureVerificationException e) {
            // 签名不对：可能是 webhook-secret 配错，或请求是伪造的
            log.warn("Stripe Webhook 签名校验失败", e);
            return ResponseEntity.badRequest().body("invalid signature");
        } catch (Exception e) {
            log.error("Stripe Webhook 验签异常", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("error");
        }

        log.info("收到 Stripe Webhook 事件, type={}, eventId={}", event.getType(), event.getId());

        // 处理事件；失败时返回 500 让 Stripe 重试，避免事件丢失
        try {
            switch (event.getType()) {
                case EVENT_CHECKOUT_COMPLETED, EVENT_ASYNC_PAYMENT_SUCCEEDED -> {
                    Session session = extractSession(event);
                    if (session == null) {
                        break;
                    }
                    // 异步支付方式下单时可能还是 unpaid，真正到账后才置为 paid
                    if (!PAYMENT_STATUS_PAID.equals(session.getPaymentStatus())) {
                        log.info("会话尚未支付完成，忽略, sessionId={}, paymentStatus={}",
                                session.getId(), session.getPaymentStatus());
                        break;
                    }
                    paymentService.handlePaymentSuccess(session);
                }
                default -> log.info("未处理的事件类型: {}", event.getType());
            }
        } catch (Exception e) {
            log.error("处理 Stripe Webhook 失败, type={}, eventId={}", event.getType(), event.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("error");
        }

        return ResponseEntity.ok("success");
    }

    /**
     * 从事件中取出 Checkout Session
     */
    private Session extractSession(Event event) {
        Optional<StripeObject> dataObject = event.getDataObjectDeserializer().getObject();
        StripeObject object;
        if (dataObject.isPresent()) {
            object = dataObject.get();
        } else {
            // 事件 API 版本与 SDK 版本不一致时 getObject() 会为空，降级强制反序列化
            try {
                object = event.getDataObjectDeserializer().deserializeUnsafe();
            } catch (EventDataObjectDeserializationException e) {
                log.error("无法解析 Stripe 事件数据对象, eventId={}", event.getId(), e);
                return null;
            }
        }
        if (!(object instanceof Session session)) {
            log.error("Stripe 事件数据对象类型不是 Checkout Session, eventId={}, type={}",
                    event.getId(), object.getClass().getName());
            return null;
        }
        return session;
    }
}
