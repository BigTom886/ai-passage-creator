package com.wc.ai_passage_creator.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理端统计查询。
 *
 * <p>都使用原生 SQL 并显式带上 {@code isDelete = 0}，因为 MyBatis-Flex 的逻辑删除
 * 不会作用于注解 SQL。</p>
 */
@Mapper
public interface StatsMapper {

    @Select("SELECT COUNT(*) FROM article WHERE isDelete = 0")
    long countArticles();

    @Select("SELECT COUNT(*) FROM article WHERE isDelete = 0 AND createTime >= CURDATE()")
    long countTodayArticles();

    @Select("SELECT COUNT(*) FROM article WHERE isDelete = 0 AND status = 'COMPLETED'")
    long countCompletedArticles();

    @Select("SELECT COUNT(*) FROM article WHERE isDelete = 0 AND status = 'FAILED'")
    long countFailedArticles();

    @Select("SELECT COUNT(*) FROM article WHERE isDelete = 0 AND status NOT IN ('COMPLETED', 'FAILED')")
    long countProcessingArticles();

    @Select("SELECT COUNT(*) FROM user WHERE isDelete = 0")
    long countUsers();

    @Select("SELECT COUNT(*) FROM user WHERE isDelete = 0 AND createTime >= CURDATE()")
    long countTodayNewUsers();

    /** 活跃用户口径：当天有创建过文章的去重用户 */
    @Select("SELECT COUNT(DISTINCT userId) FROM article WHERE isDelete = 0 AND createTime >= CURDATE()")
    long countTodayActiveUsers();

    @Select("SELECT COUNT(DISTINCT userId) FROM article "
            + "WHERE isDelete = 0 AND createTime >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)")
    long countWeekActiveUsers();

    /** 每天的创作数、成功数、失败数、活跃用户 */
    @Select("""
            SELECT DATE_FORMAT(createTime, '%Y-%m-%d') AS statDate,
                   COUNT(*) AS articleCount,
                   CAST(SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END) AS SIGNED) AS successCount,
                   CAST(SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS SIGNED) AS failedCount,
                   COUNT(DISTINCT userId) AS activeUsers
            FROM article
            WHERE isDelete = 0 AND createTime >= #{startTime}
            GROUP BY statDate
            ORDER BY statDate
            """)
    List<DailyRow> selectArticleTrend(@Param("startTime") LocalDateTime startTime);

    /** 每天的新增用户数 */
    @Select("""
            SELECT DATE_FORMAT(createTime, '%Y-%m-%d') AS statDate,
                   COUNT(*) AS newUsers
            FROM user
            WHERE isDelete = 0 AND createTime >= #{startTime}
            GROUP BY statDate
            ORDER BY statDate
            """)
    List<UserDailyRow> selectNewUserTrend(@Param("startTime") LocalDateTime startTime);

    /** 文章状态分布 */
    @Select("SELECT status, COUNT(*) AS statusCount FROM article WHERE isDelete = 0 GROUP BY status")
    List<StatusRow> selectStatusDistribution();

    /** 创作量 Top 用户 */
    @Select("""
            SELECT a.userId AS userId,
                   u.userAccount AS userAccount,
                   u.userName AS userName,
                   COUNT(*) AS articleCount
            FROM article a
            LEFT JOIN user u ON u.id = a.userId
            WHERE a.isDelete = 0
            GROUP BY a.userId, u.userAccount, u.userName
            ORDER BY articleCount DESC
            LIMIT #{limit}
            """)
    List<TopUserRow> selectTopUsers(@Param("limit") int limit);

    @Data
    @NoArgsConstructor
    class DailyRow {
        private String statDate;
        private long articleCount;
        private long successCount;
        private long failedCount;
        private long activeUsers;
    }

    @Data
    @NoArgsConstructor
    class UserDailyRow {
        private String statDate;
        private long newUsers;
    }

    @Data
    @NoArgsConstructor
    class StatusRow {
        private String status;
        private long statusCount;
    }

    @Data
    @NoArgsConstructor
    class TopUserRow {
        private Long userId;
        private String userAccount;
        private String userName;
        private long articleCount;
    }
}
