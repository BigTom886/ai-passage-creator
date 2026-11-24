package com.wc.ai_passage_creator.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import com.wc.ai_passage_creator.config.StripeConfig;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.mapper.PaymentRecordMapper;
import com.wc.ai_passage_creator.mapper.UserMapper;
import com.wc.ai_passage_creator.model.entity.PaymentRecord;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.PaymentStatusEnum;
import com.wc.ai_passage_creator.model.enums.ProductTypeEnum;
import com.wc.ai_passage_creator.service.PaymentService;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * 支付服务实现 PaymentServiceImpl
 */
@Service
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private static final String CURRENCY_USD = "usd";
    private static final long CENTS_MULTIPLIER = 100L;
    private static final String REFUND_STATUS_SUCCEEDED = "succeeded";

    @Resource
    private StripeConfig stripeConfig;

    @Resource
    private UserMapper userMapper;

    @Resource
    private PaymentRecordMapper paymentRecordMapper;

    @Override
    public String createVipPaymentSession(Long userId) throws StripeException {
        User user = getUserOrThrow(userId);
        validateNotVip(user);

        ProductTypeEnum productType = ProductTypeEnum.VIP_PERMANENT;
        Session session = createStripeSession(userId, productType);
        savePaymentRecord(userId, session, productType);

        log.info("创建支付会话成功, userId={}, sessionId={}", userId, session.getId());
        return session.getUrl();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(Session session) {
        String sessionId = session.getId();

        PaymentRecord record = findPaymentRecordBySessionId(sessionId);
        if (record == null) {
            log.warn("支付记录不存在, sessionId={}", sessionId);
            return;
        }

        // 幂等性检查：已处理过的成功/退款记录不再重复处理，避免 Stripe 重发导致重复加会员
        String status = record.getStatus();
        if (PaymentStatusEnum.SUCCEEDED.getValue().equals(status)
                || PaymentStatusEnum.REFUNDED.getValue().equals(status)) {
            log.info("支付记录已处理, sessionId={}, status={}", sessionId, status);
            return;
        }

        Long userId = record.getUserId();
        updatePaymentStatus(record.getId(), PaymentStatusEnum.SUCCEEDED, session.getPaymentIntent());
        upgradeUserToVip(userId);

        log.info("支付成功，用户已升级为 VIP, userId={}, sessionId={}", userId, sessionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)  //开始事务，出现异常则回滚
    public boolean handleRefund(Long userId, String reason) throws StripeException {
        User user = getUserOrThrow(userId);
        validateIsVip(user);

        PaymentRecord paymentRecord = findLatestSuccessfulPayment(userId);
        if (paymentRecord == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "未找到支付记录");
        }

        if (paymentRecord.getStripePaymentIntentId() == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "支付记录无效");
        }

        Refund refund = createStripeRefund(paymentRecord.getStripePaymentIntentId());
        if (!REFUND_STATUS_SUCCEEDED.equals(refund.getStatus())) {
            log.warn("退款未成功, userId={}, refundId={}, status={}", userId, refund.getId(), refund.getStatus());
            return false;
        }

        updateRefundRecord(paymentRecord.getId(), reason);
        revokeVipStatus(userId);

        log.info("退款成功，已取消 VIP 身份, userId={}, refundId={}", userId, refund.getId());
        return true;
    }

    @Override
    public Event constructEvent(String payload, String sigHeader) throws Exception {
        String webhookSecret = stripeConfig.getWebhookSecret();
        if (webhookSecret == null || webhookSecret.isBlank() || webhookSecret.startsWith("whsec_your")) {
            throw new IllegalStateException("Stripe webhook-secret 未配置，请填写真实签名密钥（本地可用 stripe listen 打印的值）");
        }
        return Webhook.constructEvent(payload, sigHeader, webhookSecret);
    }

    @Override
    public List<PaymentRecord> getPaymentRecords(Long userId) {
        return paymentRecordMapper.selectListByQuery(
                QueryWrapper.create().eq("userId", userId).orderBy("createTime", false));
    }

    /**
     * 创建 Stripe 支付会话
     */
    private Session createStripeSession(Long userId, ProductTypeEnum productType) throws StripeException {
        long amountInCents = productType.getPrice().multiply(new BigDecimal(CENTS_MULTIPLIER)).longValue();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)  //一次性付款，还有SUBSCRIPTION —— 订阅制
                .setSuccessUrl(stripeConfig.getSuccessUrl()) //用户付款后跳转的地址
                .setCancelUrl(stripeConfig.getCancelUrl()) //用户取消付款后跳转的地址
                .addLineItem(buildLineItem(productType, amountInCents))
                .putMetadata("userId", String.valueOf(userId))
                .putMetadata("productType", productType.getValue())
                .build();

        return Session.create(params);
    }

    /**
     * 构建支付行项目
     */
    private SessionCreateParams.LineItem buildLineItem(ProductTypeEnum productType, long amountInCents) {
        return SessionCreateParams.LineItem.builder()
                .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                        .setCurrency(CURRENCY_USD)  //小写
                        .setUnitAmount(amountInCents)  //分
                        .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                .setName(productType.getDescription())  //收银台上显示的标题
                                .setDescription("解锁全部高级功能，无限创作配额，终身有效") //副标题
                                .build())
                        .build())
                .setQuantity(1L)  //数量
                .build();
    }

    /**
     * 保存待支付的支付记录
     */
    private void savePaymentRecord(Long userId, Session session, ProductTypeEnum productType) {
        LocalDateTime now = LocalDateTime.now();
        PaymentRecord record = PaymentRecord.builder()
                .userId(userId)
                .stripeSessionId(session.getId())
                .amount(productType.getPrice())
                .currency(CURRENCY_USD)
                .status(PaymentStatusEnum.PENDING.getValue())
                .productType(productType.getValue())
                .description(productType.getDescription())
                .createTime(now)
                .updateTime(now)
                .build();
        paymentRecordMapper.insertSelective(record);
    }

    /**
     * 根据 Checkout Session ID 查询支付记录
     */
    private PaymentRecord findPaymentRecordBySessionId(String sessionId) {
        return paymentRecordMapper.selectOneByQuery(
                QueryWrapper.create().eq("stripeSessionId", sessionId));
    }

    /**
     * 查询用户最近一笔成功的支付记录
     */
    private PaymentRecord findLatestSuccessfulPayment(Long userId) {
        QueryWrapper queryWrapper = QueryWrapper.create()
                .eq("userId", userId)
                .eq("status", PaymentStatusEnum.SUCCEEDED.getValue())
                .orderBy("createTime", false)
                .limit(1);
        return paymentRecordMapper.selectOneByQuery(queryWrapper);
    }

    /**
     * 更新支付状态
     */
    private void updatePaymentStatus(Long recordId, PaymentStatusEnum status, String paymentIntentId) {
        PaymentRecord updateRecord = new PaymentRecord();
        updateRecord.setId(recordId);
        updateRecord.setStatus(status.getValue());
        updateRecord.setStripePaymentIntentId(paymentIntentId);
        updateRecord.setUpdateTime(LocalDateTime.now());
        paymentRecordMapper.update(updateRecord);
    }

    /**
     * 更新退款信息
     */
    private void updateRefundRecord(Long recordId, String reason) {
        LocalDateTime now = LocalDateTime.now();
        PaymentRecord updateRecord = new PaymentRecord();
        updateRecord.setId(recordId);
        updateRecord.setStatus(PaymentStatusEnum.REFUNDED.getValue());
        updateRecord.setRefundTime(now);
        updateRecord.setRefundReason(reason);
        updateRecord.setUpdateTime(now);
        paymentRecordMapper.update(updateRecord);
    }

    /**
     * 调用 Stripe 发起退款
     */
    private Refund createStripeRefund(String paymentIntentId) throws StripeException {
        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(paymentIntentId)
                .build();
        return Refund.create(params);
    }

    /**
     * 升级用户为 VIP
     */
    private void upgradeUserToVip(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        User updateUser = new User();
        updateUser.setId(userId);
        updateUser.setVipTime(now);
        updateUser.setUserRole(UserConstant.VIP_ROLE);
        updateUser.setUpdateTime(now);
        userMapper.update(updateUser);
    }

    /**
     * 撤销用户 VIP 身份
     */
    private void revokeVipStatus(Long userId) {
        // 用 UpdateChain 显式把 vipTime 置为 NULL（普通 update 会忽略 null 字段）
        UpdateChain.of(userMapper)
                .set(User::getUserRole, UserConstant.DEFAULT_ROLE)
                .set(User::getVipTime, null)
                .set(User::getUpdateTime, LocalDateTime.now())
                .where(User::getId).eq(userId)
                .update();
    }

    /**
     * 查询用户，不存在则抛异常
     */
    private User getUserOrThrow(Long userId) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "用户不存在");
        }
        return user;
    }

    /**
     * 校验用户尚未开通会员
     */
    private void validateNotVip(User user) {
        if (UserConstant.VIP_ROLE.equals(user.getUserRole())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "您已经是永久会员，无需重复购买");
        }
    }

    /**
     * 校验用户是会员（才有资格退款）
     */
    private void validateIsVip(User user) {
        if (!UserConstant.VIP_ROLE.equals(user.getUserRole())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "当前用户不是会员，无需退款");
        }
    }
}
