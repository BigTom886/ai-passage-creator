<script setup lang="ts">
  import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { Modal, message } from 'ant-design-vue'
  import ArticlePreview from '@/components/ArticlePreview.vue'
  import { articleStatusMeta } from '@/constants/article'
  import { deleteArticle, getArticleByTaskId } from '@/service/article'
  import type { ArticleVO } from '@/types/article'

  const route = useRoute()
  const router = useRouter()

  const taskId = computed(() => String(route.params.taskId ?? ''))
  const article = ref<ArticleVO | null>(null)
  const loading = ref(false)
  /** 轮询超时（生成可能已中断） */
  const stalled = ref(false)

  /** 轮询间隔与最长等待时间 */
  const POLL_INTERVAL_MS = 4000
  const MAX_POLL_MS = 20 * 60 * 1000

  let timer: ReturnType<typeof setInterval> | null = null
  let pollStartedAt = 0
  /** 防止上一次请求未返回时重复发起 */
  let inFlight = false

  const generating = computed(
    () => article.value?.status === 'PENDING' || article.value?.status === 'PROCESSING',
  )

  /** 停在人工确认检查点：不需要轮询，引导用户回去改稿 */
  const waiting = computed(() => article.value?.status === 'WAITING')

  /** 生成中是否已经有可展示的中间结果（标题 / 大纲 / 正文） */
  const hasPartial = computed(() =>
    Boolean(article.value?.mainTitle || article.value?.outline?.length || article.value?.content),
  )

  async function load(showLoading = false) {
    if (!taskId.value || inFlight) {
      return
    }
    inFlight = true
    if (showLoading) {
      loading.value = true
    }
    try {
      article.value = await getArticleByTaskId(taskId.value)
      if (article.value && article.value.status !== 'PENDING' && article.value.status !== 'PROCESSING') {
        stopPolling()
      }
    } catch (error) {
      if (showLoading) {
        message.error(error instanceof Error ? error.message : '文章加载失败')
      }
    } finally {
      inFlight = false
      if (showLoading) {
        loading.value = false
      }
    }
  }

  /** 生成中的任务没有 SSE 订阅时，用轮询兜底刷新 */
  function startPolling() {
    if (timer) {
      return
    }
    stalled.value = false
    pollStartedAt = Date.now()
    timer = setInterval(() => {
      // 超过最长等待时间就停止，避免后端任务中断时无限请求
      if (Date.now() - pollStartedAt > MAX_POLL_MS) {
        stopPolling()
        stalled.value = true
        return
      }
      // 页面在后台时不轮询，回到前台会立即补一次
      if (document.hidden) {
        return
      }
      load()
    }, POLL_INTERVAL_MS)
  }

  function stopPolling() {
    if (timer) {
      clearInterval(timer)
      timer = null
    }
  }

  /** 从后台切回前台时立即刷新一次 */
  function handleVisibilityChange() {
    if (!document.hidden && generating.value) {
      load()
      if (!timer) {
        startPolling()
      }
    }
  }

  function handleDelete() {
    if (!article.value) {
      return
    }
    Modal.confirm({
      title: '确认删除这篇文章？',
      content: '删除后不可恢复',
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await deleteArticle(article.value!.id)
          message.success('删除成功')
          router.push('/passage')
        } catch (error) {
          message.error(error instanceof Error ? error.message : '删除失败')
        }
      },
    })
  }

  /** 重新加载当前 taskId 的文章，并根据状态决定是否轮询 */
  async function refresh() {
    stopPolling()
    await load(true)
    if (generating.value) {
      startPolling()
    }
  }

  onMounted(() => {
    document.addEventListener('visibilitychange', handleVisibilityChange)
    refresh()
  })
  // 同一个路由记录下 taskId 变化时（例如从一篇详情直接跳到另一篇）也要重新加载
  watch(taskId, refresh)

  onBeforeUnmount(() => {
    document.removeEventListener('visibilitychange', handleVisibilityChange)
    stopPolling()
  })
</script>

<template>
  <div class="page">
    <a-card :bordered="false" :loading="loading">
      <template #title>
        <div class="card-title">
          <a-space>
            <a-button size="small" @click="router.push('/passage')">返回列表</a-button>
            <span>{{ article?.mainTitle || article?.topic || '文章详情' }}</span>
          </a-space>
          <a-space>
            <a-button
              v-if="article?.status === 'COMPLETED'"
              type="primary"
              size="small"
              @click="router.push(`/passage/full/${article.taskId}`)"
            >
              查看完整文章
            </a-button>
            <a-button v-if="article" danger size="small" @click="handleDelete">删除</a-button>
          </a-space>
        </div>
      </template>

      <a-alert
        v-if="generating && !stalled"
        type="info"
        show-icon
        :message="`任务${articleStatusMeta(article?.status).text}，页面每 4 秒自动刷新`"
        class="alert"
      />

      <a-alert
        v-if="waiting"
        type="warning"
        show-icon
        message="文章正在等待你确认，确认后才会继续生成下一步"
        class="alert"
      >
        <template #action>
          <a-button
            size="small"
            type="primary"
            @click="router.push({ path: '/passage/edit', query: { taskId } })"
          >
            继续创作
          </a-button>
        </template>
      </a-alert>

      <a-alert
        v-if="stalled"
        type="warning"
        show-icon
        message="生成时间过长，任务可能已中断，请返回列表重新生成"
        class="alert"
      />

      <div v-if="generating && !hasPartial" class="generating-panel">
        <a-spin size="large" />
        <p class="generating-title">文章正在生成中</p>
        <p class="generating-desc">
          标题、大纲、正文会陆续出现在这里，页面每 4 秒自动刷新，完成后自动展示全文
        </p>
      </div>

      <ArticlePreview
        v-else-if="article"
        :main-title="article.mainTitle"
        :sub-title="article.subTitle"
        :topic="article.topic"
        :article-style="article.style"
        :status="article.status"
        :outline="article.outline"
        :images="article.images"
        :cover-image="article.coverImage"
        :content="article.content"
        :error-message="article.errorMessage"
      />

      <a-empty v-else-if="!loading" description="文章不存在或已被删除">
        <a-button type="primary" @click="router.push('/passage')">返回列表</a-button>
      </a-empty>
    </a-card>
  </div>
</template>

<style scoped>
  .page {
    max-width: 900px;
    margin: 0 auto;
  }

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .alert {
    margin-bottom: 16px;
  }

  .generating-panel {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 56px 16px;
    text-align: center;
  }

  .generating-title {
    margin: 8px 0 0;
    font-size: 15px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.85);
  }

  .generating-desc {
    margin: 0;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }
</style>
