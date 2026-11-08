import { request, unwrap } from './http'
import type { LoginParams, Page, RegisterParams, UserInfo } from '@/types/user'

/**
 * 用户接口
 *
 * 注意：这些接口对应的后端 UserController 目前尚未实现，
 * 前端已按约定契约写好，后端补齐后即可直接联调。
 * 契约详见 docs/API.md
 */

/** 用户登录 */
export function login(params: LoginParams) {
  return unwrap<UserInfo>(request.post('/user/login', params))
}

/** 用户注册 */
export function register(params: RegisterParams) {
  return unwrap<number>(request.post('/user/register', params))
}

/** 获取当前登录用户信息 */
export function getCurrentUser() {
  return unwrap<UserInfo>(request.get('/user/current'))
}

/** 退出登录 */
export function logout() {
  return unwrap<boolean>(request.post('/user/logout'))
}

/** 分页查询用户列表（管理员） */
export function getUserList(params: { pageNum?: number; pageSize?: number }) {
  return unwrap<Page<UserInfo>>(request.get('/user/list', { params }))
}
