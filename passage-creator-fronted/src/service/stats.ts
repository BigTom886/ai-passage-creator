import { request, unwrap } from './http'
import type { AdminStats } from '@/types/stats'

/** 管理端统计概览（仅管理员） */
export function getAdminStats() {
  return unwrap<AdminStats>(request.get('/stats/admin'))
}
