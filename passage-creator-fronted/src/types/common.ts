/**
 * 通用类型定义
 */

/** 后端 MyBatis-Flex 分页结构 */
export interface PageResult<T> {
  /** 当前页数据 */
  records: T[]
  /** 当前页号 */
  pageNumber: number
  /** 每页条数 */
  pageSize: number
  /** 总页数 */
  totalPage: number
  /** 总条数 */
  totalRow: number
}
