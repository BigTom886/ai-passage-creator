import { request, unwrap } from './http'
import type { PageResult } from '@/types/common'
import type {
  ArticleFullVO,
  ArticleId,
  ArticlePageQuery,
  ArticleQuota,
  ArticleStyleOption,
  ArticleVO,
} from '@/types/article'

/** 发起文章生成，返回 taskId */
export function generateArticle(topic: string, style?: string, imageSources?: string[]) {
  return unwrap<string>(
    request.post('/article/generate', undefined, {
      // 后端按逗号分隔解析配图方式
      params: { topic, style, imageSources: imageSources?.length ? imageSources.join(',') : undefined },
    }),
  )
}

/** 获取可选的文章风格 */
export function listArticleStyles() {
  return unwrap<ArticleStyleOption[]>(request.get('/article/styles'))
}

/** 获取当前用户今日的创作配额（会员不限次数） */
export function getArticleQuota() {
  return unwrap<ArticleQuota>(request.get('/article/quota'))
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

/**
 * 以下三个接口是人工确认检查点：
 * 后端先校验任务是否停在对应阶段，再用条件更新推进，
 * 重复点击或并发请求只会成功一次。
 */

/** 确认标题（可用用户修改后的内容），后端随即生成大纲 */
export function confirmTitle(
  taskId: string,
  payload: { mainTitle: string; subTitle?: string },
) {
  return unwrap<ArticleVO>(
    request.post(`/article/${encodeURIComponent(taskId)}/title/confirm`, payload),
  )
}

/** 确认大纲（可用用户修改后的内容），后端随即生成正文 */
export function confirmOutline(
  taskId: string,
  sections: Array<{ title: string; points: string[] }>,
) {
  return unwrap<ArticleVO>(
    request.post(`/article/${encodeURIComponent(taskId)}/outline/confirm`, { sections }),
  )
}

/** 确认正文（可用用户修改后的内容），后端随即生成配图 */
export function confirmContent(taskId: string, content: string) {
  return unwrap<ArticleVO>(
    request.post(`/article/${encodeURIComponent(taskId)}/content/confirm`, { content }),
  )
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
