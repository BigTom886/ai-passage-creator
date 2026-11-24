package com.wc.ai_passage_creator.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.stripe.exception.StripeException;
import com.wc.ai_passage_creator.aop.AuthCheck;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.model.entity.PaymentRecord;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.service.PaymentService;
import com.wc.ai_passage_creator.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

/**
 * 支付控制器
 *
 */
@RestController @RequestMapping("/payment") @Slf4j @Tag(name = "PaymentController", description = "支付接口")
public class PaymentController
{

    @Resource
    private PaymentService paymentService;

    @Resource
    private UserService userService;

    /**
     * 创建 VIP 支付会话
     */
    @PostMapping("/create-vip-session") @Operation(summary = "创建 VIP 支付会话")
    public BaseResponse<String> createVipPaymentSession(HttpServletRequest request)
    {
        User loginUser = userService.getLoginUser(request);
        try
        {
            String sessionUrl = paymentService.createVipPaymentSession(loginUser.getId());
            return ResultUtils.success(sessionUrl);
        } catch (BusinessException e)
        {
            throw e;
        } catch (StripeException e)
        {
            log.error("创建 Stripe 支付会话失败, userId={}", loginUser.getId(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "创建支付会话失败");
        }
    }

    /**
     * 申请退款
     */
    @PostMapping("/refund") @Operation(summary = "申请退款") @AuthCheck(mustRole = UserConstant.VIP_ROLE)
    public BaseResponse<Boolean> refund(@RequestParam(required = false) String reason, HttpServletRequest request)
    {
        User loginUser = userService.getLoginUser(request);
        try
        {
            boolean success = paymentService.handleRefund(loginUser.getId(), reason);
            return ResultUtils.success(success);
        } catch (BusinessException e)
        {
            throw e;
        } catch (StripeException e)
        {
            log.error("退款失败, userId={}", loginUser.getId(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "退款失败");
        }
    }

    /**
     * 获取当前用户支付记录
     */
    @GetMapping("/records") @Operation(summary = "获取当前用户支付记录")
    public BaseResponse<List<PaymentRecord>> getPaymentRecords(HttpServletRequest request)
    {
        User loginUser = userService.getLoginUser(request);
        List<PaymentRecord> records = paymentService.getPaymentRecords(loginUser.getId());
        return ResultUtils.success(records);
    }
}
