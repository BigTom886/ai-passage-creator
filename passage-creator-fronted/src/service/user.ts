import type { AxiosResponse } from 'axios'
import {
  createUser as createUserApi,
  deleteUser as deleteUserApi,
  getLoginUser as getLoginUserApi,
  listUserVoByPage as listUserVoByPageApi,
  updateUser as updateUserApi,
  userLogin as userLoginApi,
  userLogout as userLogoutApi,
  userRegister as userRegisterApi,
} from '@/api/userController'
import type {
  DeleteUserPayload,
  LoginUser,
  UserId,
  UserItem,
  UserQueryPayload,
  UserUpdatePayload,
} from '@/types/user'

/**
 * 用户模块接口封装
 *
 * 直接透传 openapi2ts 生成的调用，只在「雪花 id」这一处做类型桥接：
 * 运行时响应经过无损解析后 id 是字符串，而生成的类型仍写作 number。
 * 页面层统一从这里调用，不用再关心这个差异。
 */

/** 后端统一响应结构（与 openapi2ts 生成的 BaseResponse* 保持一致） */
export interface ApiResponse<T> {
  code?: number
  data?: T
  message?: string
}

/** 分页结果（对应后端 PageUserVO） */
export interface UserPage<T> {
  records?: T[]
  pageNumber?: number
  pageSize?: number
  totalPage?: number
  totalRow?: number
}

/** 把响应体里的 id 类型修正为 string（运行时本来就是 string） */
function toLoginUser(
  res: AxiosResponse<ApiResponse<API.LoginUserVO>>,
): AxiosResponse<ApiResponse<LoginUser>> {
  return res as unknown as AxiosResponse<ApiResponse<LoginUser>>
}

/** 用户登录 */
export function userLogin(body: API.UserLoginRequest) {
  return userLoginApi(body).then(toLoginUser)
}

/** 获取当前登录用户 */
export function getLoginUser() {
  return getLoginUserApi().then(toLoginUser)
}

/** 用户注销 */
export function userLogout() {
  return userLogoutApi()
}

/** 用户注册 */
export function userRegister(body: API.UserRegisterRequest) {
  return userRegisterApi(body)
}

/** 管理员创建用户，返回新用户 id */
export function createUser(body: API.UserCreateRequest) {
  return createUserApi(body)
}

/** 管理员删除用户 */
export function deleteUser(body: DeleteUserPayload) {
  return deleteUserApi(body as unknown as API.DeleteRequest)
}

/** 管理员更新用户 */
export function updateUser(body: UserUpdatePayload) {
  return updateUserApi(body as unknown as API.UserUpdateRequest)
}

/** 管理员分页查询用户列表 */
export function listUserVoByPage(body: UserQueryPayload) {
  return listUserVoByPageApi(body as unknown as API.UserQueryRequest).then((res) => {
    const payload = res.data
    const page = payload.data
    return {
      ...res,
      data: {
        ...payload,
        data: page
          ? { ...page, records: (page.records ?? []) as UserItem[] }
          : page,
      },
    }
  })
}

/** 把任意来源的 id 规范成字符串（localStorage 旧缓存里可能是 number） */
export function normalizeUserId(id?: UserId | number): UserId | undefined {
  return id === undefined || id === null ? undefined : String(id)
}
