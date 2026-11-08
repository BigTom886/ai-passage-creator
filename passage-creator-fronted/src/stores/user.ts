import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import type { UserInfo } from '@/types/user'
import * as userService from '@/service/user'

const STORAGE_KEY = 'ai-passage-creator:user'

/** 从 localStorage 读取缓存的登录信息 */
function readCache(): UserInfo | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? (JSON.parse(raw) as UserInfo) : null
  } catch {
    return null
  }
}

/** 写入 localStorage 缓存登录信息 */
function writeCache(user: UserInfo | null) {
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
  const userInfo = ref<UserInfo | null>(readCache())

  const isLogin = computed(() => userInfo.value !== null)

  /** 用户展示名：优先昵称，其次账号 */
  const displayName = computed(() => userInfo.value?.userName || userInfo.value?.userAccount || '')

  async function login(userAccount: string, userPassword: string) {
    const user = await userService.login({ userAccount, userPassword })
    setUser(user)
    return user
  }

  async function logout() {
    try {
      await userService.logout()
    } catch {
      // 后端登出接口失败也要保证本地状态被清理
    } finally {
      setUser(null)
    }
  }

  /** 刷新当前登录用户信息 */
  async function refreshUserInfo() {
    try {
      const user = await userService.getCurrentUser()
      setUser(user)
    } catch {
      // 未登录或接口未实现时保持现状
    }
  }

  function setUser(user: UserInfo | null) {
    userInfo.value = user
    writeCache(user)
  }

  return { userInfo, isLogin, displayName, login, logout, refreshUserInfo, setUser }
})
