/**
 * 支付模块的前端类型
 *
 * 生成的 `API.PaymentRecord` 把 `id` / `userId` 都写成了 number：
 * - `userId` 是雪花 ID，必须按字符串保存，否则精度丢失；
 * - `id` 虽然是自增主键，但统一成字符串可以避免后续分表或迁移时出问题。
 */

/** 支付记录（对应后端 PaymentRecord） */
export type PaymentRecord = Omit<API.PaymentRecord, 'id' | 'userId'> & {
  id?: string
  userId?: string
}
