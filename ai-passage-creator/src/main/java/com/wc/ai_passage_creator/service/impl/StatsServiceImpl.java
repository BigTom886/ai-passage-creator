package com.wc.ai_passage_creator.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.mapper.StatsMapper;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO.Overview;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO.StatusCount;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO.TopUser;
import com.wc.ai_passage_creator.model.vo.AdminStatsVO.TrendPoint;
import com.wc.ai_passage_creator.service.StatsService;

import jakarta.annotation.Resource;

/**
 * 管理端统计实现。
 */
@Service
public class StatsServiceImpl implements StatsService {

    /** 趋势图展示天数 */
    private static final int TREND_DAYS = 14;

    /** Top 创作者数量 */
    private static final int TOP_USER_LIMIT = 10;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 状态展示顺序；SQL 里出现的未知状态会追加到末尾 */
    private static final List<String> STATUS_ORDER = List.of("COMPLETED", "PROCESSING", "WAITING", "PENDING",
            "FAILED");

    @Resource
    private StatsMapper statsMapper;

    @Override
    public AdminStatsVO getAdminStats() {
        long completed = statsMapper.countCompletedArticles();
        long failed = statsMapper.countFailedArticles();

        Overview overview = Overview.builder()
                .totalArticles(statsMapper.countArticles())
                .todayArticles(statsMapper.countTodayArticles())
                .completedArticles(completed)
                .failedArticles(failed)
                .processingArticles(statsMapper.countProcessingArticles())
                .totalUsers(statsMapper.countUsers())
                .todayNewUsers(statsMapper.countTodayNewUsers())
                .todayActiveUsers(statsMapper.countTodayActiveUsers())
                .weekActiveUsers(statsMapper.countWeekActiveUsers())
                .successRate(computeSuccessRate(completed, failed))
                .build();

        return AdminStatsVO.builder()
                .overview(overview)
                .trend(buildTrend())
                .statusDistribution(buildStatusDistribution())
                .topUsers(buildTopUsers())
                .build();
    }

    /**
     * 近 14 天趋势：SQL 只返回有数据的日期，这里把缺失日期补成 0，保证折线图连续。
     */
    private List<TrendPoint> buildTrend() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(TREND_DAYS - 1L);

        Map<String, StatsMapper.DailyRow> articleMap = statsMapper
                .selectArticleTrend(start.atStartOfDay()).stream()
                .collect(Collectors.toMap(StatsMapper.DailyRow::getStatDate, Function.identity(), (a, b) -> a));

        Map<String, Long> newUserMap = statsMapper.selectNewUserTrend(start.atStartOfDay()).stream()
                .collect(Collectors.toMap(StatsMapper.UserDailyRow::getStatDate,
                        StatsMapper.UserDailyRow::getNewUsers, (a, b) -> a));

        List<TrendPoint> trend = new ArrayList<>(TREND_DAYS);
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate day = start.plusDays(i);
            String date = day.format(DATE_FORMATTER);
            StatsMapper.DailyRow row = articleMap.get(date);

            trend.add(TrendPoint.builder()
                    .date(date)
                    .articleCount(row == null ? 0 : row.getArticleCount())
                    .successCount(row == null ? 0 : row.getSuccessCount())
                    .failedCount(row == null ? 0 : row.getFailedCount())
                    .activeUsers(row == null ? 0 : row.getActiveUsers())
                    .newUsers(newUserMap.getOrDefault(date, 0L))
                    .build());
        }
        return trend;
    }

    /**
     * 状态分布：先按固定顺序补 0，未知状态追加到末尾，前端饼图图例才稳定。
     */
    private List<StatusCount> buildStatusDistribution() {
        Map<String, Long> statusMap = statsMapper.selectStatusDistribution().stream()
                .collect(Collectors.toMap(StatsMapper.StatusRow::getStatus,
                        StatsMapper.StatusRow::getStatusCount, (a, b) -> a));

        List<StatusCount> distribution = new ArrayList<>();
        for (String status : STATUS_ORDER) {
            distribution.add(StatusCount.builder().status(status)
                    .statusCount(statusMap.getOrDefault(status, 0L)).build());
            statusMap.remove(status);
        }
        statusMap.forEach((status, count) -> distribution.add(StatusCount.builder().status(status)
                .statusCount(count).build()));
        return distribution;
    }

    private List<TopUser> buildTopUsers() {
        return statsMapper.selectTopUsers(TOP_USER_LIMIT).stream()
                .map(row -> TopUser.builder()
                        .userId(row.getUserId())
                        .userAccount(row.getUserAccount())
                        .userName(row.getUserName())
                        .articleCount(row.getArticleCount())
                        .build())
                .toList();
    }

    /**
     * 成功率 = 已完成 / (已完成 + 失败)，进行中的任务不计入分母。
     * 返回 0~100，保留 1 位小数。
     */
    private double computeSuccessRate(long completed, long failed) {
        long finished = completed + failed;
        if (finished <= 0) {
            return 0D;
        }
        return Math.round(completed * 1000.0 / finished) / 10.0;
    }
}
