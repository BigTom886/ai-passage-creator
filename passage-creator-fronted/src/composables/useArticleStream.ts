import { ref } from 'vue'
import { openArticleStream } from '@/service/article'
import type { ArticleImageItem, ArticleOutlineItem } from '@/types/article'

interface OutlinePayload {
  sections?: Array<{ title: string; points: string[] }>
}

/**
 * 文章生成 SSE 状态机。
 *
 * 页面只需要：start(taskId) 开始订阅，模板里直接读这些 ref；
 * 组件卸载或用户点“停止”时调用 stop()。
 */
export function useArticleStream() {
  /** 是否正在接收事件 */
  const running = ref(false)
  /** 当前阶段提示，来自 STEP_START 的 payload */
  const stage = ref('')
  const mainTitle = ref('')
  const subTitle = ref('')
  const outline = ref<ArticleOutlineItem[]>([])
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
    mainTitle.value = ''
    subTitle.value = ''
    outline.value = []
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
   * 订阅某个任务。
   *
   * @param taskId     POST /article/generate 返回的任务 ID
   * @param onFinished 收到 ALL_COMPLETE 时回调（通常用来重新查一次完整文章）
   */
  function start(taskId: string, onFinished?: () => void) {
    stop()
    reset()
    running.value = true

    closeStream = openArticleStream(taskId, {
      onOpen: () => {
        running.value = true
      },
      onEvent: (type, payload) => handleEvent(type, payload, onFinished),
      onError: () => {
        if (running.value) {
          errorMessage.value = '连接中断，请稍后到列表查看生成结果'
        }
      },
    })
  }

  function handleEvent(type: string, payload: string, onFinished?: () => void) {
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

      case 'AGENT2_COMPLETE': {
        const data = parseJson<OutlinePayload>(payload)
        outline.value = (data?.sections ?? []).map((section, index) => ({
          section: index + 1,
          title: section.title,
          points: section.points ?? [],
        }))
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

      case 'ALL_COMPLETE':
        finished.value = true
        running.value = false
        stop()
        onFinished?.()
        break

      case 'ERROR':
        errorMessage.value = payload || '生成失败'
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
    mainTitle,
    subTitle,
    outline,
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
