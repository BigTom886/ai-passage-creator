/**
 * 管理端统计类型（GET /stats/admin）
 */

/** 核心指标 */
export interface AdminStatsOverview {
  /** 总创作数 */
  totalArticles: number
  /** 今日创作数 */
  todayArticles: number
  /** 已完成数 */
  completedArticles: number
  /** 失败数 */
  failedArticles: number
  /** 进行中任务数 */
  processingArticles: number
  /** 总用户数 */
  totalUsers: number
  /** 今日新增用户 */
  todayNewUsers: number
  /** 今日活跃用户（当天有创作） */
  todayActiveUsers: number
  /** 近 7 天活跃用户 */
  weekActiveUsers: number
  /** 成功率（0~100，保留 1 位小数） */
  successRate: number
}

/** 每日趋势点 */
export interface AdminStatsTrendPoint {
  /** yyyy-MM-dd */
  date: string
  articleCount: number
  successCount: number
  failedCount: number
  activeUsers: number
  newUsers: number
}

/** 状态分布 */
export interface AdminStatsStatusCount {
  /** PENDING / PROCESSING / WAITING / COMPLETED / FAILED */
  status: string
  statusCount: number
}

/** 创作量 Top 用户 */
export interface AdminStatsTopUser {
  /** 雪花 ID，lossless-json 解析后为字符串 */
  userId: string
  userAccount?: string
  userName?: string
  articleCount: number
}

/** 管理端统计结果 */
export interface AdminStats {
  overview: AdminStatsOverview
  trend: AdminStatsTrendPoint[]
  statusDistribution: AdminStatsStatusCount[]
  topUsers: AdminStatsTopUser[]
}
