/**
 * 用户模块的前端类型
 *
 * openapi2ts 生成的 `API.*` 类型把后端 `Long id` 映射成了 `number`，但后端 id
 * 是雪花算法生成的 18~19 位整数，超过了 JS 安全整数上限（2^53 - 1）。
 * 原生 `JSON.parse` 会把末位舍入掉，回传给后端就找不到那一行，update / delete
 * 会直接失败。
 *
 * 前端改用 lossless-json 无损解析（见 `src/request.ts`），超出安全范围的整数
 * 以字符串保留，所以这里的 id 是 `string`。生成目录 `src/api/` 不能手工修改，
 * 因此在这里补一份 id 类型正确的前端类型。
 */

/** 用户 id：雪花 ID，字符串形式保存以避免精度丢失 */
export type UserId = string

/** 把生成的类型里的 id 换成字符串版本 */
export type WithStringId<T> = Omit<T, 'id'> & { id?: UserId }

/** 列表中的用户信息（对应后端 UserVO） */
export type UserItem = WithStringId<API.UserVO>

/** 登录用户信息（对应后端 LoginUserVO） */
export type LoginUser = WithStringId<API.LoginUserVO>

/** 更新用户请求（对应后端 UserUpdateRequest） */
export type UserUpdatePayload = WithStringId<API.UserUpdateRequest>

/** 删除用户请求（对应后端 DeleteRequest） */
export type DeleteUserPayload = WithStringId<API.DeleteRequest>

/** 用户分页查询请求（对应后端 UserQueryRequest） */
export type UserQueryPayload = WithStringId<API.UserQueryRequest>
