import { request, unwrap } from './http'
import type {
  PassageGenerateParams,
  PassageInfo,
  PassageQueryParams,
  PassageSaveParams,
} from '@/types/passage'
import type { Page } from '@/types/common'

/**
 * AI 段落接口
 *
 * 注意：这些接口对应的后端 PassageController 目前尚未实现，
 * 前端已按约定契约写好，后端补齐后即可直接联调。
 * 契约详见 docs/API.md
 */

/** 分页查询段落列表 */
export function getPassageList(params: PassageQueryParams) {
  return unwrap<Page<PassageInfo>>(request.get('/passage/list', { params }))
}

/** 查询段落详情 */
export function getPassage(id: number) {
  return unwrap<PassageInfo>(request.get(`/passage/${id}`))
}

/** 新增段落 */
export function createPassage(data: PassageSaveParams) {
  return unwrap<number>(request.post('/passage/save', data))
}

/** 编辑段落 */
export function updatePassage(data: PassageSaveParams) {
  return unwrap<boolean>(request.post('/passage/edit', data))
}

/** 批量删除段落 */
export function deletePassage(ids: number[]) {
  return unwrap<boolean>(request.post('/passage/delete', ids))
}

/** 调用 AI 生成段落正文 */
export function generatePassage(data: PassageGenerateParams) {
  return unwrap<string>(request.post('/passage/generate', data, { timeout: 120000 }))
}
