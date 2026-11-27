package com.wc.ai_passage_creator.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wc.ai_passage_creator.aop.AuthCheck;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO;
import com.wc.ai_passage_creator.service.StatsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;

/**
 * 管理端数据统计接口。
 */
@RestController
@RequestMapping("/stats")
@Tag(name = "StatsController", description = "管理端数据统计")
public class StatsController {

    @Resource
    private StatsService statsService;

    @GetMapping("/admin")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @Operation(summary = "管理端统计概览", description = "创作数量、成功率、用户活跃度、近 14 天趋势、状态分布、Top 创作者；仅管理员可访问")
    public BaseResponse<AdminStatsVO> getAdminStats() {
        return ResultUtils.success(statsService.getAdminStats());
    }
}
