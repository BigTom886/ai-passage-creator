# 前端依赖的接口契约

前端已按下列契约写好调用逻辑（见 `src/service/`），后端实现后即可直接联调。
所有接口均以 `BaseResponse<T>` 包装：

```json
{ "code": 0, "data": {}, "message": "" }
```

`code` 取值沿用后端 `ErrorCode`：`0` 成功、`40000` 参数错误、`40100` 未登录、`40101` 无权限、`40400` 数据不存在、`50000` 系统异常。
`code === 40100` 时前端会自动跳转登录页。

## 一、用户模块 `/user`

### POST `/user/login` 登录

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| userAccount | string | 是 | 账号 |
| userPassword | string | 是 | 密码 |

响应 `data`（UserVO）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | number | 用户 id |
| userAccount | string | 账号 |
| userName | string | 昵称 |
| avatar | string | 头像地址 |
| createTime | string | 创建时间 |

### POST `/user/register` 注册

请求体：`{ userAccount, userPassword, checkCode? }`，响应 `data` 为新用户 id（number）。

### GET `/user/current` 当前登录用户

响应 `data` 为 UserVO。后端应校验登录态，未登录返回 `40100`。

### POST `/user/logout` 退出登录

响应 `data` 为 boolean。

### GET `/user/list` 用户列表（管理员）

Query：`pageNum`、`pageSize`；响应 `data` 为 `{ total: number, list: UserVO[] }`。

## 二、段落模块 `/passage`

### GET `/passage/list` 段落列表

Query：`pageNum`、`pageSize`、`keyword`（按标题 / 正文模糊搜索）。
响应 `data` 为 `{ total: number, list: PassageInfo[] }`。

### GET `/passage/{id}` 段落详情

响应 `data` 为 PassageInfo。

### POST `/passage/save` 新增段落

请求体：`{ title, content, prompt?, model? }`，响应 `data` 为新段落 id。

### POST `/passage/edit` 编辑段落

请求体：`{ id, title, content, prompt?, model? }`，响应 `data` 为 boolean。

### POST `/passage/delete` 批量删除

请求体：`number[]`（段落 id 数组），响应 `data` 为 boolean。

### POST `/passage/generate` AI 生成正文

请求体：`{ prompt, model? }`（`model` 省略时用后端默认模型），响应 `data` 为生成的正文字符串。
前端该请求超时设置为 120s。

## 三、数据结构

### UserVO

```ts
{ id: number, userAccount: string, userName: string, avatar?: string, createTime?: string }
```

### PassageInfo

```ts
{
  id: number
  title: string
  content: string
  prompt?: string
  model?: string
  userId?: number
  createTime?: string
  updateTime?: string
}
```

## 四、约定

- 后端路径前缀为 `/api`（`server.servlet.context-path`），前端 `src/request.ts` 中的 `baseURL` 已配置为 `http://localhost:8567/api`。
- 登录态由后端 Session / Cookie 维护，前端携带 `withCredentials: true`。
- 后端接口实现完成后，重新执行 `npm run openapi2ts` 可把接口补进 `src/api/`（自动生成目录，请勿手工修改）。
