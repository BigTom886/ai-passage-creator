<script setup lang="ts">
  import { computed, onBeforeUnmount, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import ArticlePreview from '@/components/ArticlePreview.vue'
  import TopicInsights from '@/components/TopicInsights.vue'
  import { useArticleStream } from '@/composables/useArticleStream'
  import { CREATION_QUOTA } from '@/constants/article'
  import { generateArticle, getArticleByTaskId } from '@/service/article'
  import type { ArticleVO } from '@/types/article'

  const router = useRouter()

  const topic = ref('')
  const taskId = ref('')

  const {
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
  } = useArticleStream()

  /** 列表查询回来的最终文章 */
  const finalArticle = ref<ArticleVO | null>(null)

  const hasResult = computed(
    () => Boolean(mainTitle.value || content.value || finalArticle.value || finished.value),
  )

  const previewStatus = computed(() => {
    if (errorMessage.value) {
      return 'FAILED'
    }
    if (running.value) {
      return 'PROCESSING'
    }
    return finalArticle.value?.status || (finished.value ? 'COMPLETED' : '')
  })

  const previewContent = computed(
    () => content.value || finalArticle.value?.content || '',
  )
  const previewOutline = computed(() =>
    outline.value.length ? outline.value : (finalArticle.value?.outline ?? []),
  )
  const previewImages = computed(() =>
    images.value.length ? images.value : (finalArticle.value?.images ?? []),
  )

  async function handleGenerate() {
    const text = topic.value.trim()
    if (!text) {
      message.warning('请先填写文章选题')
      return
    }

    finalArticle.value = null
    try {
      taskId.value = await generateArticle(text)
      message.success('生成任务已提交')
      start(taskId.value, async () => {
        // 收到 ALL_COMPLETE 后重新查一次，拿到落库后的完整结果
        try {
          finalArticle.value = await getArticleByTaskId(taskId.value)
        } catch {
          // 查询失败不影响已经流式展示的内容
        }
      })
    } catch (error) {
      message.error(error instanceof Error ? error.message : '发起生成失败')
    }
  }

  /** 点击热门选题，回填到选题输入框 */
  function handleSelectTopic(value: string) {
    if (running.value) {
      return
    }
    topic.value = value
  }

  function handleStop() {
    stop()
    message.info('已停止接收实时内容，后端仍会继续生成')
  }

  onBeforeUnmount(stop)
</script>

<template>
  <div class="page">
    <TopicInsights
      :quota-total="CREATION_QUOTA.total"
      :quota-remaining="CREATION_QUOTA.remaining"
      @select-topic="handleSelectTopic"
    />

    <a-card :bordered="false">
      <template #title>
        <div class="card-title">
          <span>AI 文章创作</span>
          <a-button size="small" @click="router.push('/passage')">我的文章</a-button>
        </div>
      </template>

      <a-form layout="vertical">
        <a-form-item label="文章选题">
          <a-textarea
            v-model:value="topic"
            :rows="3"
            :disabled="running"
            placeholder="例如：Spring Boot 依赖注入的三个核心注解"
            allow-clear
          />
        </a-form-item>

        <a-space>
          <a-button type="primary" :loading="running" @click="handleGenerate">
            {{ running ? '生成中...' : '开始生成' }}
          </a-button>
          <a-button v-if="running" danger @click="handleStop">停止接收</a-button>
          <a-button v-if="taskId" @click="router.push(`/passage/detail/${taskId}`)">
            查看详情
          </a-button>
          <a-button
            v-if="taskId && !running && (finished || finalArticle?.status === 'COMPLETED')"
            type="primary"
            ghost
            @click="router.push(`/passage/full/${taskId}`)"
          >
            查看完整文章
          </a-button>
        </a-space>
      </a-form>

      <div v-if="running" class="stage">
        <a-spin size="small" />
        <span class="stage-text">{{ stage || '任务已提交，等待模型响应...' }}</span>
        <span class="hint">正文会逐字输出，请保持页面打开</span>
      </div>

      <a-alert
        v-if="errorMessage"
        class="alert"
        type="error"
        show-icon
        :message="errorMessage"
      />

      <ArticlePreview
        v-if="hasResult"
        :main-title="mainTitle || finalArticle?.mainTitle"
        :sub-title="subTitle || finalArticle?.subTitle"
        :topic="finalArticle?.topic || topic"
        :status="previewStatus"
        :outline="previewOutline"
        :images="previewImages"
        :cover-image="coverImage || finalArticle?.coverImage"
        :content="previewContent"
      />
    </a-card>
  </div>
</template>

<style scoped>
  .page {
    display: flex;
    flex-direction: column;
    gap: 16px;
    max-width: 1080px;
    margin: 0 auto;
  }

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .stage {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 16px;
    padding: 12px 16px;
    background: #f6ffed;
    border: 1px solid #b7eb8f;
    border-radius: 8px;
  }

  .stage-text {
    color: rgba(0, 0, 0, 0.75);
  }

  .hint {
    margin-left: auto;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .alert {
    margin-top: 16px;
  }
</style>
