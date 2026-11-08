/**
 * 用户相关类型定义
 * 与后端 UserController 的返回结构保持一致
 */

/** 用户信息 */
export interface UserInfo {
  /** 用户 id */
  id: number
  /** 账号 */
  userAccount: string
  /** 昵称 */
  userName: string
  /** 头像 url */
  avatar?: string
  /** 创建时间（后端返回的字符串格式） */
  createTime?: string
}

/** 登录参数 */
export interface LoginParams {
  userAccount: string
  userPassword: string
}

/** 注册参数 */
export interface RegisterParams {
  userAccount: string
  userPassword: string
  /** 验证码（后端开启验证码校验时必填） */
  checkCode?: string
}

/** 分页结果 */
export interface Page<T> {
  /** 总条数 */
  total: number
  /** 当前页数据 */
  list: T[]
}
