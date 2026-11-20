import { ref } from 'vue'
import { openArticleStream } from '@/service/article'
import { parseOutlineMarkdown } from '@/utils/outline'
import type { ArticleImageItem, ArticleOutlineItem } from '@/types/article'

interface OutlinePayload {
  sections?: Array<{ title: string; points: string[] }>
}

export interface ArticleStreamHandlers {
  /** 某一阶段结束，需要切到人工确认界面 */
  onStageDone?: (phase: string) => void
  /** 整条流水线结束（配图也生成完） */
  onFinished?: () => void
}

/**
 * 文章生成 SSE 状态机（人工介入版）。
 *
 * 每个阶段都是「先 start() 订阅，再调用后端 confirm 接口」：
 * start() 会等到连接建立（最多 1.5s）再返回，避免丢了流开头的 token；
 * 收到 STAGE_DONE 后关闭连接，等用户改稿确认后再订阅下一次。
 *
 * 注意：start() 不会清空已累计的数据（标题 / 大纲 / 正文要跨阶段展示），
 * 新开一篇文章时请显式调用 reset()。
 */
export function useArticleStream() {
  /** 是否正在接收事件 */
  const running = ref(false)
  /** 当前阶段提示，来自 STEP_START 的 payload */
  const stage = ref('')
  /** 当前流水线阶段，由 STAGE_DONE 或页面初始化写入 */
  const phase = ref('')
  const mainTitle = ref('')
  const subTitle = ref('')
  const outline = ref<ArticleOutlineItem[]>([])
  /** 大纲流式原文（Markdown），用于边收边解析 */
  const outlineRaw = ref('')
  /** 正文（流式过程中不断追加） */
  const content = ref('')
  const images = ref<ArticleImageItem[]>([])
  const coverImage = ref('')
  const errorMessage = ref('')
  /** 是否已收到终态（ALL_COMPLETE / ERROR） */
  const finished = ref(false)

  let closeStream: (() => void) | null = null

  function reset() {
    stage.value = ''
    phase.value = ''
    mainTitle.value = ''
    subTitle.value = ''
    outline.value = []
    outlineRaw.value = ''
    content.value = ''
    images.value = []
    coverImage.value = ''
    errorMessage.value = ''
    finished.value = false
  }

  /** 停止接收（不会取消后端生成） */
  function stop() {
    closeStream?.()
    closeStream = null
    running.value = false
  }

  /**
   * 订阅某个任务的当前阶段。
   *
   * @returns 连接建立（或超时 / 出错兜底）后 resolve，调用方随即发起 POST 推进阶段
   */
  function start(taskId: string, handlers: ArticleStreamHandlers = {}): Promise<void> {
    stop()
    running.value = true
    errorMessage.value = ''

    return new Promise<void>((resolve) => {
      let settled = false
      const settle = () => {
        if (!settled) {
          settled = true
          resolve()
        }
      }
      // 连接迟迟建不起来时不要一直卡住确认按钮
      const timer = setTimeout(settle, 1500)

      closeStream = openArticleStream(taskId, {
        onOpen: () => {
          running.value = true
          clearTimeout(timer)
          settle()
        },
        onEvent: (type, payload) => {
          handleEvent(type, payload, handlers)
          if (type === 'STAGE_DONE' || type === 'ALL_COMPLETE' || type === 'ERROR') {
            clearTimeout(timer)
            settle()
          }
        },
        onError: () => {
          if (running.value) {
            errorMessage.value = '连接中断，请刷新页面查看最新进度'
          }
          clearTimeout(timer)
          settle()
        },
      })
    })
  }

  function handleEvent(type: string, payload: string, handlers: ArticleStreamHandlers) {
    switch (type) {
      case 'STEP_START':
        stage.value = payload
        break

      case 'AGENT1_COMPLETE': {
        const data = parseJson<{ mainTitle?: string; subTitle?: string }>(payload)
        if (data) {
          mainTitle.value = data.mainTitle ?? ''
          subTitle.value = data.subTitle ?? ''
        }
        break
      }

      case 'AGENT2_STREAMING':
        // 大纲以 Markdown 形式流式返回，边收边解析，章节会出现得越来越完整
        outlineRaw.value += payload
        outline.value = parseOutlineMarkdown(outlineRaw.value)
        break

      case 'AGENT2_COMPLETE': {
        const data = parseJson<OutlinePayload>(payload)
        // 以流结束后解析出的结构化大纲为准
        if (data?.sections) {
          outline.value = data.sections.map((section, index) => ({
            section: index + 1,
            title: section.title,
            points: section.points ?? [],
          }))
        }
        outlineRaw.value = ''
        break
      }

      case 'AGENT3_STREAMING':
        content.value += payload
        break

      case 'AGENT3_COMPLETE': {
        const data = parseJson<{ content?: string }>(payload)
        if (data?.content !== undefined) {
          content.value = data.content
        }
        break
      }

      case 'IMAGE_COMPLETE': {
        const data = parseJson<{ image?: ArticleImageItem }>(payload)
        if (data?.image) {
          images.value.push(data.image)
        }
        break
      }

      case 'AGENT5_COMPLETE': {
        const data = parseJson<{ images?: ArticleImageItem[]; coverImage?: string | null }>(payload)
        if (data?.images) {
          images.value = data.images
        }
        if (data?.coverImage) {
          coverImage.value = data.coverImage
        }
        break
      }

      case 'STAGE_DONE': {
        // 一个阶段跑完，等用户改稿确认；必须先关连接，否则 EventSource 会自动重连
        const data = parseJson<{ phase?: string }>(payload)
        phase.value = data?.phase ?? ''
        running.value = false
        stop()
        handlers.onStageDone?.(phase.value)
        break
      }

      case 'ALL_COMPLETE':
        phase.value = 'COMPLETED'
        finished.value = true
        running.value = false
        stop()
        handlers.onFinished?.()
        break

      case 'ERROR':
        errorMessage.value = payload || '生成失败'
        phase.value = 'FAILED'
        finished.value = true
        running.value = false
        stop()
        break
    }
  }

  function parseJson<T>(payload: string): T | null {
    try {
      return JSON.parse(payload) as T
    } catch {
      return null
    }
  }

  return {
    running,
    stage,
    phase,
    mainTitle,
    subTitle,
    outline,
    /** 大纲流式原文：阶段进行中直接展示，能看到逐字输出 */
    outlineRaw,
    content,
    images,
    coverImage,
    errorMessage,
    finished,
    start,
    stop,
    reset,
  }
}
