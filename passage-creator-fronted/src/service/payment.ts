import { request, unwrap } from './http'
import type { PaymentRecord } from '@/types/payment'

/**
 * 会员支付接口封装
 *
 * 与 `service/article.ts` 一样直接走 `request`，不依赖生成的 `src/api/`，
 * 这样 id 类型可以统一按字符串处理（雪花 ID 精度问题）。
 */

/** 创建 VIP 支付会话，返回 Stripe Checkout 收银台地址 */
export function createVipPaymentSession() {
  return unwrap<string>(request.post('/payment/create-vip-session'))
}

/** 获取当前用户的支付记录，按创建时间倒序 */
export function getPaymentRecords() {
  return unwrap<PaymentRecord[]>(request.get('/payment/records'))
}

/** 申请退款，成功后会员身份会被撤销 */
export function refundVip(reason?: string) {
  return unwrap<boolean>(
    request.post('/payment/refund', undefined, {
      params: { reason: reason?.trim() || undefined },
    }),
  )
}
