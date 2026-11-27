/** 文章状态展示配置 */
export const ARTICLE_STATUS_META: Record<string, { text: string; color: string }> = {
  PENDING: { text: '排队中', color: 'default' },
  PROCESSING: { text: '生成中', color: 'processing' },
  WAITING: { text: '待确认', color: 'warning' },
  COMPLETED: { text: '已完成', color: 'success' },
  FAILED: { text: '失败', color: 'error' },
}

/** 文章风格文案，用于接口未就绪或历史数据的兜底展示 */
export const ARTICLE_STYLE_TEXT: Record<string, string> = {
  tech: '科技风格',
  emotional: '情感风格',
  educational: '教育风格',
  humorous: '轻松幽默风格',
}

/** 取风格对应的文案，未知风格原样展示 */
export function articleStyleText(style?: string) {
  if (!style) {
    return ''
  }
  return ARTICLE_STYLE_TEXT[style] ?? style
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
  { value: 'WAITING', label: '待确认' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'FAILED', label: '失败' },
]

/** 流水线阶段文案，与后端 PipelinePhaseEnum 一一对应 */
export const PIPELINE_PHASE_TEXT: Record<string, string> = {
  CREATED: '已创建',
  TITLE_GENERATING: '正在生成标题',
  WAIT_TITLE: '待确认标题',
  OUTLINE_GENERATING: '正在生成大纲',
  WAIT_OUTLINE: '待确认大纲',
  CONTENT_GENERATING: '正在生成正文',
  WAIT_CONTENT: '待确认正文',
  IMAGE_GENERATING: '正在生成配图',
  COMPLETED: '已完成',
  FAILED: '失败',
}

/** 是否需要人工确认：用于列表页展示「继续创作」和详情页提示 */
export function isWaitingPhase(phase?: string) {
  return Boolean(phase && phase.startsWith('WAIT_'))
}

/** 创作页左侧的智能体流程，与流水线五个步骤一一对应 */
export const CREATION_STEPS = [
  { title: '生成标题', desc: 'AI 分析选题，生成爆款标题' },
  { title: '规划大纲', desc: '构建文章结构，理清脉络' },
  { title: '撰写正文', desc: '流式生成高质量文章内容' },
  { title: '分析配图', desc: '智能分析配图需求和位置' },
  { title: '生成配图', desc: '自动匹配高清无版权图片' },
  { title: '图文合成', desc: '将配图插入正文，完美呈现' },
]

/**
 * 创作页可选的配图方式。
 * NANO_BANANA 暂无实现类，先占位但不可选；PICSUM 仅用于系统降级，不对外开放。
 * vipOnly 标记会员专享方式：非会员不可选。
 */
export const IMAGE_METHOD_OPTIONS = [
  { value: 'PEXELS', label: 'Pexels', disabled: false, vipOnly: false },
  { value: 'NANO_BANANA', label: 'Nano Banana', disabled: true, vipOnly: false },
  { value: 'MERMAID', label: 'Mermaid', disabled: false, vipOnly: false },
  { value: 'ICONIFY', label: 'Iconify', disabled: false, vipOnly: false },
  { value: 'EMOJI_PACK', label: '表情包', disabled: false, vipOnly: true },
  { value: 'SVG_DIAGRAM', label: 'SVG', disabled: false, vipOnly: true },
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

/** 非会员每日创作上限，与后端 ArticleConstant.FREE_DAILY_ARTICLE_LIMIT 保持一致 */
export const FREE_DAILY_ARTICLE_LIMIT = 10
