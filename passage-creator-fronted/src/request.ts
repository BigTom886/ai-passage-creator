import axios from 'axios'
import { message } from 'ant-design-vue'
import { parse } from 'lossless-json'

// 创建 Axios 实例
const myAxios = axios.create({
  baseURL: 'http://localhost:8567/api',
  timeout: 60000,
  withCredentials: true, // 必须！携带 Cookie
})

/**
 * 数字解析策略
 *
 * 后端 id 是雪花算法生成的 Long（18~19 位），超过了 JS 安全整数上限
 * Number.MAX_SAFE_INTEGER（2^53 - 1）。用原生 JSON.parse 会把末位舍入掉，
 * 例如 478061759190560768 会变成 478061759190560800，回传给后端就找不到
 * 那一行，update / delete 会直接失败。
 *
 * 所以这里用 lossless-json 解析：安全范围内的整数仍是 number，
 * 超出范围的整数保留原始字符串，不丢精度。
 */
function parseNumber(value: string): number | string {
  const num = Number(value)
  // 非整数（浮点数）或安全整数 → 用 number；超出安全范围的整数 → 保留原始字符串
  if (!Number.isInteger(num) || Number.isSafeInteger(num)) {
    return num
  }
  return value
}

/** 覆盖 axios 默认的 JSON.parse，改用无损解析 */
myAxios.defaults.transformResponse = [
  (data: unknown) => {
    if (typeof data !== 'string') {
      return data
    }
    try {
      return parse(data, undefined, { parseNumber })
    } catch {
      // 非 JSON 响应（如纯文本）原样返回
      return data
    }
  },
]

// 全局响应拦截器
myAxios.interceptors.response.use(
  function (response) {
    const { data } = response
    // 未登录
    if (data.code === 40100) {
      if (
        !response.request.responseURL.includes('user/get/login') &&
        !response.request.responseURL.includes('user/login') &&
        !response.request.responseURL.includes('user/logout') &&
        !window.location.pathname.includes('/user/login')
      ) {
        message.warning('请先登录')
        // 动态引入 router，避免 request -> router -> service -> request 的循环依赖
        import('@/router').then(({ default: router }) => {
          router.push({
            path: '/user/login',
            query: { redirect: router.currentRoute.value.fullPath },
          })
        })
      }
    }
    return response
  },
  function (error) {
    message.error(error?.response?.data?.message || '网络异常，请稍后重试')
    return Promise.reject(error)
  },
)

export default myAxios
