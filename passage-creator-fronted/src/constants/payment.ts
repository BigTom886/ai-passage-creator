/**
 * 会员与支付相关常量
 * 与后端 ProductTypeEnum / PaymentStatusEnum 保持一致
 */

/** 支付状态展示配置 */
export const PAYMENT_STATUS_META: Record<string, { text: string; color: string }> = {
  PENDING: { text: '待支付', color: 'processing' },
  SUCCEEDED: { text: '支付成功', color: 'success' },
  FAILED: { text: '支付失败', color: 'error' },
  REFUNDED: { text: '已退款', color: 'default' },
}

/** 取支付状态对应的文案与颜色，未知状态原样展示 */
export function paymentStatusMeta(status?: string) {
  if (status && PAYMENT_STATUS_META[status]) {
    return PAYMENT_STATUS_META[status]
  }
  return { text: status || '未知', color: 'default' }
}

/** 产品类型文案 */
export const PRODUCT_TYPE_TEXT: Record<string, string> = {
  VIP_PERMANENT: '永久会员',
}

/** 取产品类型对应的文案，未知类型原样展示 */
export function productTypeText(productType?: string) {
  if (!productType) {
    return '-'
  }
  return PRODUCT_TYPE_TEXT[productType] ?? productType
}

/** 永久会员产品信息，与后端 ProductTypeEnum.VIP_PERMANENT 对应 */
export const VIP_PRODUCT = {
  value: 'VIP_PERMANENT',
  name: '永久会员',
  price: 199,
  currency: 'USD',
  currencySymbol: '$',
  /** 后端以分为单位创建 Stripe 会话，这里仅用于展示 */
  description: '一次付费，永久有效',
}

/** 会员权益列表 */
export const VIP_BENEFITS = [
  {
    icon: '♾️',
    title: '无限 AI 创作',
    desc: '不受次数限制地生成标题、大纲、正文与配图。',
  },
  {
    icon: '🎨',
    title: '全部配图方式',
    desc: '解锁 Pexels、Mermaid、Iconify、表情包、SVG 等全部配图能力。',
  },
  {
    icon: '📄',
    title: '一键导出',
    desc: '支持导出 PDF 与 Markdown，随时带走你的作品。',
  },
  {
    icon: '👑',
    title: '永久有效',
    desc: '一次付费，终身享有会员身份，无需续费。',
  },
]

/** 会员状态提示语 */
export const VIP_PURCHASE_TIPS = [
  '支付由 Stripe 安全处理，支持主流信用卡。',
  '支付成功后会员状态由 Webhook 异步同步，通常几秒内生效。',
  '如支付后状态未更新，请稍后刷新页面或联系管理员。',
]
