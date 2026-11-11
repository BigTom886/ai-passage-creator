package com.wc.ai_passage_creator.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.ResultUtils;

import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/health")
public class HealthController {

    /**
     * 健康检查
     */
    @Operation(summary = "健康检查", description = "检查后端服务是否可用")
    @GetMapping("/")
    public BaseResponse<String> healthCheck() {
        return ResultUtils.success("ok");
    }
}

