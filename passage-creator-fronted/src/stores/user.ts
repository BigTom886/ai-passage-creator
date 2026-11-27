import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getLoginUser, normalizeUserId, userLogin, userLogout } from '@/service/user'
import { USER_ROLE_ADMIN, USER_ROLE_VIP } from '@/constants/user'
import type { LoginUser } from '@/types/user'

const STORAGE_KEY = 'ai-passage-creator:user'

/** 从 localStorage 读取缓存的登录信息 */
function readCache(): LoginUser | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return null
    }
    const cached = JSON.parse(raw) as LoginUser
    // 旧版本缓存的 id 是 number，统一成字符串，避免精度不一致
    return { ...cached, id: normalizeUserId(cached.id) }
  } catch {
    return null
  }
}

/** 写入 localStorage 缓存登录信息 */
function writeCache(user: LoginUser | null) {
  try {
    if (user) {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(user))
    } else {
      localStorage.removeItem(STORAGE_KEY)
    }
  } catch {
    // localStorage 不可用时忽略，不影响主流程
  }
}

/** 登录态：用户信息 + 登录 / 登出 */
export const useUserStore = defineStore('user', () => {
  const loginUser = ref<LoginUser | null>(readCache())

  const isLogin = computed(() => loginUser.value !== null)

  /** 是否管理员：决定能否访问 /admin 下的页面 */
  const isAdmin = computed(() => loginUser.value?.userRole === USER_ROLE_ADMIN)

  /** 是否永久会员：决定会员中心的展示形态 */
  const isVip = computed(() => loginUser.value?.userRole === USER_ROLE_VIP)

  /** 成为会员的时间 */
  const vipTime = computed(() => loginUser.value?.vipTime)

  /** 用户展示名：优先昵称，其次账号 */
  const displayName = computed(() => loginUser.value?.userName || loginUser.value?.userAccount || '')

  /** 登录：成功后把后端返回的登录用户信息写入本地缓存 */
  async function login(userAccount: string, userPassword: string) {
    const res = await userLogin({ userAccount, userPassword })
    const body = res.data
    if (body.code !== 0 || !body.data) {
      throw new Error(body.message || '登录失败')
    }
    setUser(body.data)
    return body.data
  }

  async function logout() {
    try {
      await userLogout()
    } catch {
      // 后端登出接口失败也要保证本地状态被清理
    } finally {
      setUser(null)
    }
  }

  /**
   * 刷新当前登录用户信息（用于会话续期 / 支付成功后同步最新资料）
   * @returns 最新的用户信息；接口失败或未登录时返回 null
   */
  async function refreshLoginUser(): Promise<LoginUser | null> {
    try {
      const res = await getLoginUser()
      const body = res.data
      if (body.code === 0 && body.data) {
        setUser(body.data)
        return body.data
      }
      if (body.code === 40100) {
        // 服务端会话已失效，清除本地缓存
        setUser(null)
      }
    } catch {
      // 接口异常时保持现状，避免网络抖动导致误退出
    }
    return null
  }

  function setUser(user: LoginUser | null) {
    loginUser.value = user
    writeCache(user)
  }

  return {
    loginUser,
    isLogin,
    isAdmin,
    isVip,
    vipTime,
    displayName,
    login,
    logout,
    refreshLoginUser,
    setUser,
  }
})
