/**
 * AI 段落（文章）相关类型定义
 * 与后端 PassageController 的返回结构保持一致
 */

/** 段落信息 */
export interface PassageInfo {
  /** 段落 id */
  id: number
  /** 标题 */
  title: string
  /** 正文内容 */
  content: string
  /** 生成该段落使用的提示词 */
  prompt?: string
  /** 使用的模型名称 */
  model?: string
  /** 所属用户 id */
  userId?: number
  /** 创建时间 */
  createTime?: string
  /** 更新时间 */
  updateTime?: string
}

/** 新增 / 编辑段落参数 */
export interface PassageSaveParams {
  /** 编辑时必填 */
  id?: number
  title: string
  content: string
  prompt?: string
  model?: string
}

/** 列表查询参数 */
export interface PassageQueryParams {
  pageNum?: number
  pageSize?: number
  /** 按标题 / 正文模糊搜索 */
  keyword?: string
}

/** AI 生成参数 */
export interface PassageGenerateParams {
  /** 提示词 */
  prompt: string
  /** 模型名称，为空时使用后端默认模型 */
  model?: string
}
