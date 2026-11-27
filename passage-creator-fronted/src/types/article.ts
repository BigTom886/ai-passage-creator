/**
 * 文章相关类型，与后端 ArticleVO / ArticleService 保持一致。
 *
 * id 可能是 number 或 string：后端 Long 超出 JS 安全整数范围，
 * request.ts 用 lossless-json 解析时会把它保留成字符串。
 */
export type ArticleId = string | number

/** 大纲项 */
export interface ArticleOutlineItem {
  /** 章节序号，从 1 开始 */
  section: number
  /** 章节标题 */
  title: string
  /** 章节要点 */
  points: string[]
}

/** 配图项 */
export interface ArticleImageItem {
  position: number
  url: string
  method?: string
  keywords?: string
  sectionTitle?: string
  description?: string
  /** cover / inline */
  type?: string
  /** photo / icon / emoji / diagram */
  role?: string
}

/** 文章视图（GET /article/{taskId} 与分页列表的 records） */
export interface ArticleVO {
  id: ArticleId
  taskId: string
  userId: ArticleId
  topic: string
  /** tech / emotional / educational / humorous */
  style?: string
  mainTitle?: string
  subTitle?: string
  outline?: ArticleOutlineItem[]
  content?: string
  fullContent?: string
  coverImage?: string
  images?: ArticleImageItem[]
  /**
   * 流水线阶段（人工介入流程）：
   * TITLE_GENERATING / WAIT_TITLE / OUTLINE_GENERATING / WAIT_OUTLINE /
   * CONTENT_GENERATING / WAIT_CONTENT / IMAGE_GENERATING / COMPLETED / FAILED
   */
  phase?: string
  status: string
  errorMessage?: string
  createTime?: string
  completedTime?: string
}

/** 可选的文章风格（GET /article/styles） */
export interface ArticleStyleOption {
  value: string
  text: string
}

/** 完整文章（GET /article/{taskId}/full，正文与配图按需合成） */
export interface ArticleFullVO {
  mainTitle?: string
  subTitle?: string
  /** 带配图的 Markdown 全文 */
  fullContent: string
}

/** 今日创作配额（GET /article/quota） */
export interface ArticleQuota {
  /** 是否不限次数（会员 / 管理员） */
  unlimited: boolean
  /** 每日上限，会员为空 */
  limit?: number
  /** 今日已用次数 */
  used: number
  /** 今日剩余次数，会员为空 */
  remaining?: number
}

/** 分页查询参数（POST /article/list/page/vo） */
export interface ArticlePageQuery {
  pageNum?: number
  pageSize?: number
  /** PENDING / PROCESSING / COMPLETED / FAILED */
  status?: string
  /** 仅管理员生效 */
  userId?: ArticleId
  /** 搜索关键字，后端同时对 topic 和 mainTitle 做模糊匹配 */
  searchKey?: string
}
