import request from '@/request'

/** 后端统一响应结构 */
export interface BaseResponse<T> {
  code: number
  data: T
  message: string
}

/**
 * 统一解包后端响应：
 * - code === 0 视为成功，返回 data
 * - 其余情况抛出异常，页面层统一用 try/catch + message 提示
 */
export async function unwrap<T>(promise: Promise<{ data: BaseResponse<T> }>): Promise<T> {
  const response = await promise
  const body = response.data
  if (body.code !== 0) {
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

/** 导出 axios 实例，供需要自定义 config 的场景使用 */
export { request }
