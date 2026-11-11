/**
 * 通用类型定义
 *
 * 用户模块的接口与类型已由 openapi2ts 自动生成到 `src/api/`，
 * 此处仅保留尚未有后端实现（PassageController）的通用结构。
 */

/** 分页结果（约定契约，后端段落接口补齐后改用生成的 API.Page* 类型） */
export interface Page<T> {
  /** 总条数 */
  total: number
  /** 当前页数据 */
  list: T[]
}
