/** 文章状态展示配置 */
export const ARTICLE_STATUS_META: Record<string, { text: string; color: string }> = {
  PENDING: { text: '排队中', color: 'default' },
  PROCESSING: { text: '生成中', color: 'processing' },
  COMPLETED: { text: '已完成', color: 'success' },
  FAILED: { text: '失败', color: 'error' },
}

/** 取状态对应的文案与颜色，未知状态原样展示 */
export function articleStatusMeta(status?: string) {
  if (status && ARTICLE_STATUS_META[status]) {
    return ARTICLE_STATUS_META[status]
  }
  return { text: status || '未知', color: 'default' }
}

/** 分页查询的状态筛选项 */
export const ARTICLE_STATUS_OPTIONS = [
  { value: 'PENDING', label: '排队中' },
  { value: 'PROCESSING', label: '生成中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'FAILED', label: '失败' },
]

/** 创作页的热门选题，点击后直接填入选题输入框 */
export const HOT_TOPICS = [
  '2026年AI如何改变职场',
  '程序员如何提升竞争力',
  '远程办公的利与弊',
  '如何培养深度思考',
  '新能源汽车趋势',
  '健康饮食指南',
]

/** 创作页的爆款技巧提示 */
export const WRITING_TIPS = [
  { title: '抓住痛点', desc: '直击用户最关心的问题' },
  { title: '制造悬念', desc: '让读者产生好奇心' },
  { title: '数字吸引', desc: '使用具体数据增加说服力' },
]

/**
 * 创作配额占位数据。
 * 后端暂未提供配额查询接口，接口就绪后改为从服务端获取。
 */
export const CREATION_QUOTA = {
  total: 3,
  remaining: 1,
}
