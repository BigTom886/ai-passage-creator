package com.wc.ai_passage_creator.model.vo;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理端数据统计概览。
 *
 * <p>包含核心指标、近 14 天趋势、任务状态分布和创作量 Top 用户，
 * 前端用 ECharts 渲染。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 核心指标
     */
    private Overview overview;

    /**
     * 近 N 天趋势（按日期升序，缺失日期补 0）
     */
    private List<TrendPoint> trend;

    /**
     * 文章状态分布
     */
    private List<StatusCount> statusDistribution;

    /**
     * 创作量 Top 用户
     */
    private List<TopUser> topUsers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Overview implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 总创作数 */
        private long totalArticles;
        /** 今日创作数 */
        private long todayArticles;
        /** 已完成数 */
        private long completedArticles;
        /** 失败数 */
        private long failedArticles;
        /** 进行中（非完成 / 非失败） */
        private long processingArticles;
        /** 总用户数 */
        private long totalUsers;
        /** 今日新增用户 */
        private long todayNewUsers;
        /** 今日活跃用户（当天有创作的用户） */
        private long todayActiveUsers;
        /** 近 7 天活跃用户 */
        private long weekActiveUsers;
        /** 成功率（0~100，保留 1 位小数） */
        private double successRate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrendPoint implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** yyyy-MM-dd */
        private String date;
        private long articleCount;
        private long successCount;
        private long failedCount;
        private long activeUsers;
        private long newUsers;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusCount implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** PENDING / PROCESSING / WAITING / COMPLETED / FAILED */
        private String status;
        private long statusCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopUser implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Long userId;
        private String userAccount;
        private String userName;
        private long articleCount;
    }
}
