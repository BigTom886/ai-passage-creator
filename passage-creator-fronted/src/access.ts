import router from '@/router'
import { message } from 'ant-design-vue'
import { useUserStore } from '@/stores/user'

/**
 * 全局权限校验
 * - 管理员页面（/admin 前缀）仅限 admin 角色访问
 * - 角色取自登录时缓存的用户信息（后端 LoginUserVO.userRole）
 */
router.beforeEach((to, _from, next) => {
  const toUrl = to.fullPath
  if (!toUrl.startsWith('/admin')) {
    next()
    return
  }

  const userStore = useUserStore()
  if (!userStore.isAdmin) {
    message.error('没有权限')
    next(`/user/login?redirect=${to.fullPath}`)
    return
  }
  next()
})
