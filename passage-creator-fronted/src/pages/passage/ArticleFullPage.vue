<script setup lang="ts">
  import { computed, onMounted, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import MarkdownBody from '@/components/MarkdownBody.vue'
  import { getArticleFull } from '@/service/article'
  import type { ArticleFullVO } from '@/types/article'

  const route = useRoute()
  const router = useRouter()

  const taskId = computed(() => String(route.params.taskId ?? ''))
  const loading = ref(false)
  const article = ref<ArticleFullVO | null>(null)
  const errorMessage = ref('')

  // 模型有时会在正文开头再输出一次 "# 主标题"；页面已单独展示标题时才去掉
  const bodyMarkdown = computed(() => {
    const text = article.value?.fullContent ?? ''
    const withoutTitle = article.value?.mainTitle ? text.replace(/^#\s+.*$/m, '') : text
    return withoutTitle.trim()
  })

  async function load() {
    loading.value = true
    errorMessage.value = ''
    try {
      article.value = await getArticleFull(taskId.value)
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : '完整文章加载失败'
    } finally {
      loading.value = false
    }
  }

  onMounted(load)
</script>

<template>
  <div class="page">
    <a-card :bordered="false" :loading="loading">
      <template #title>
        <div class="card-title">
          <a-space>
            <a-button size="small" @click="router.push('/passage')">返回列表</a-button>
            <span>{{ article?.mainTitle || '完整文章' }}</span>
          </a-space>
          <a-button size="small" @click="router.back()">返回</a-button>
        </div>
      </template>

      <a-alert
        v-if="errorMessage"
        type="error"
        show-icon
        :message="errorMessage"
      />

      <template v-else-if="article">
        <h1 class="article-title">{{ article.mainTitle }}</h1>
        <p v-if="article.subTitle" class="article-subtitle">{{ article.subTitle }}</p>
        <MarkdownBody :content="bodyMarkdown" />
      </template>

      <a-empty v-else-if="!loading" description="文章不存在或尚未生成完成" />
    </a-card>
  </div>
</template>

<style scoped>
  .page {
    max-width: 860px;
    margin: 0 auto;
  }

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .article-title {
    margin: 8px 0 8px;
    font-size: 28px;
    color: rgba(0, 0, 0, 0.88);
  }

  .article-subtitle {
    margin: 0 0 24px;
    color: rgba(0, 0, 0, 0.55);
    font-size: 16px;
  }
</style>
