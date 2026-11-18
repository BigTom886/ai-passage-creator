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

  let timer: ReturnType<typeof setInterval> | null = null

  const generating = computed(
    () => article.value?.status === 'PENDING' || article.value?.status === 'PROCESSING',
  )

  async function load(showLoading = false) {
    if (!taskId.value) {
      return
    }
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
    timer = setInterval(() => load(), 4000)
  }

  function stopPolling() {
    if (timer) {
      clearInterval(timer)
      timer = null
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

  onMounted(refresh)
  // 同一个路由记录下 taskId 变化时（例如从一篇详情直接跳到另一篇）也要重新加载
  watch(taskId, refresh)

  onBeforeUnmount(stopPolling)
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
        v-if="generating"
        type="info"
        show-icon
        :message="`任务${articleStatusMeta(article?.status).text}，页面每 4 秒自动刷新`"
        class="alert"
      />

      <ArticlePreview
        v-if="article"
        :main-title="article.mainTitle"
        :sub-title="article.subTitle"
        :topic="article.topic"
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
</style>
