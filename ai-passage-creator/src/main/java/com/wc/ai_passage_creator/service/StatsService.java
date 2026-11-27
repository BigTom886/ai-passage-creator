package com.wc.ai_passage_creator.service;

import com.wc.ai_passage_creator.model.vo.AdminStatsVO;

/**
 * 管理端数据统计。
 */
public interface StatsService {

    /**
     * 获取统计概览：核心指标、近 14 天趋势、状态分布、Top 创作者。
     *
     * @return 统计结果
     */
    AdminStatsVO getAdminStats();
}
