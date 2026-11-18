import { request, unwrap } from './http'
import type { PageResult } from '@/types/common'
import type { ArticleFullVO, ArticleId, ArticlePageQuery, ArticleVO } from '@/types/article'

/** 发起文章生成，返回 taskId */
export function generateArticle(topic: string) {
  return unwrap<string>(
    request.post('/article/generate', undefined, { params: { topic } }),
  )
}

/** 按 taskId 查询文章详情 */
export function getArticleByTaskId(taskId: string) {
  return unwrap<ArticleVO | null>(
    request.get(`/article/${encodeURIComponent(taskId)}`),
  )
}

/** 分页查询当前用户的文章 */
export function listArticleByPage(query: ArticlePageQuery) {
  return unwrap<PageResult<ArticleVO>>(
    request.post('/article/list/page/vo', query),
  )
}

/** 查看完整文章：后端在请求时把正文和配图合成为 Markdown */
export function getArticleFull(taskId: string) {
  return unwrap<ArticleFullVO>(
    request.get(`/article/${encodeURIComponent(taskId)}/full`),
  )
}

/**
 * 导出 PDF 的地址。
 *
 * 支持文件选择器的浏览器用 fetch 读取流、边生成边写入用户选的文件；
 * 其他浏览器则退化为浏览器原生下载。
 */
export function getArticlePdfUrl(taskId: string): string {
  const baseUrl = String(request.defaults.baseURL ?? '')
  return `${baseUrl}/article/${encodeURIComponent(taskId)}/export/pdf`
}

/** 删除文章（普通用户只能删自己的） */
export function deleteArticle(id: ArticleId) {
  return unwrap<boolean>(request.post('/article/delete', { id }))
}

export interface ArticleStreamHandlers {
  /** 连接建立 */
  onOpen?: () => void
  /** 收到一条消息：type 形如 AGENT3_STREAMING，payload 是冒号后的内容 */
  onEvent: (type: string, payload: string) => void
  /** 连接异常（浏览器还会自动重连，页面需要自行决定是否 stop） */
  onError?: () => void
}

/**
 * 订阅文章生成事件流。
 *
 * 后端返回 text/event-stream，每条消息格式为 "TYPE:内容"：
 * - STEP_START:正在生成标题
 * - AGENT3_STREAMING:正文增量
 * - AGENT3_COMPLETE:{"content":"..."}
 * - ALL_COMPLETE:{"taskId":"...","articleId":1}
 * - ERROR:失败原因
 *
 * 收到终态事件后必须主动 close，否则 EventSource 会自动重连。
 *
 * @returns 取消订阅的函数
 */
export function openArticleStream(
  taskId: string,
  handlers: ArticleStreamHandlers,
): () => void {
  const baseUrl = String(request.defaults.baseURL ?? '')
  const url = `${baseUrl}/article/stream/${encodeURIComponent(taskId)}`
  const source = new EventSource(url, { withCredentials: true })

  source.onopen = () => handlers.onOpen?.()

  source.onmessage = (event: MessageEvent<string>) => {
    const data = event.data ?? ''
    const index = data.indexOf(':')
    const type = index === -1 ? data : data.slice(0, index)
    const payload = index === -1 ? '' : data.slice(index + 1)

    handlers.onEvent(type, payload)

    if (type === 'ALL_COMPLETE' || type === 'ERROR') {
      source.close()
    }
  }

  source.onerror = () => {
    // 服务端正常关闭连接时 readyState 已经是 CLOSED，不算异常
    if (source.readyState !== EventSource.CLOSED) {
      handlers.onError?.()
    }
  }

  return () => source.close()
}
