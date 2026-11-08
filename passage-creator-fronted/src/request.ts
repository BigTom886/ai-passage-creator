import axios from 'axios'
import { message } from 'ant-design-vue'

// 创建 Axios 实例
const myAxios = axios.create({
  baseURL: 'http://localhost:8567/api',
  timeout: 60000,
  withCredentials: true, // 必须！携带 Cookie
})

// 全局响应拦截器
myAxios.interceptors.response.use(
  function (response) {
    const { data } = response
    // 未登录
    if (data.code === 40100) {
      if (
        !response.request.responseURL.includes('user/get/login') &&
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
