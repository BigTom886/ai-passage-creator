<script setup lang="ts">
  import { computed } from 'vue'
  import MarkdownBody from '@/components/MarkdownBody.vue'
  import { articleStatusMeta, articleStyleText } from '@/constants/article'
  import type { ArticleImageItem, ArticleOutlineItem } from '@/types/article'

  interface Props {
    mainTitle?: string
    subTitle?: string
    topic?: string
    status?: string
    /** 文章风格 value，用于展示标签 */
    articleStyle?: string
    outline?: ArticleOutlineItem[]
    images?: ArticleImageItem[]
    coverImage?: string
    content?: string
    fullContent?: string
    errorMessage?: string
  }

  const props = withDefaults(defineProps<Props>(), {
    mainTitle: '',
    subTitle: '',
    topic: '',
    status: '',
    articleStyle: '',
    outline: () => [],
    images: () => [],
    coverImage: '',
    content: '',
    fullContent: '',
    errorMessage: '',
  })

  const statusMeta = computed(() => articleStatusMeta(props.status))
  const styleText = computed(() => articleStyleText(props.articleStyle))

  // 后端在生成中会返回 outline / images 为 null，这里统一兜底成数组，
  // 否则模板里的 outline.length 会抛异常导致整个预览区域渲染失败
  const outlineItems = computed(() => props.outline ?? [])
  const imageItems = computed(() => props.images ?? [])

  /** 大纲字号；正文暂时与大纲保持一致，便于对比效果 */
  const OUTLINE_FONT_SIZE = 14
  const contentFontSize = `${OUTLINE_FONT_SIZE}px`
  const displayTitle = computed(() => props.mainTitle || props.topic || '未命名文章')
  // 正文只展示纯文本：优先 content；没有时从 fullContent 里去掉 Markdown 图片语法
  const displayContent = computed(() => {
    const text = props.content ? props.content : stripImageMarkdown(props.fullContent ?? '')
    // 模型可能在正文开头重复输出 "# 主标题"；只有标题确实单独展示时才去掉
    const withoutTitle = props.mainTitle ? text.replace(/^#\s+.*$/m, '') : text
    return withoutTitle.replace(/^\n+/, '')
  })

  /** 去掉 ![](url) 形式的图片语法，避免正文区域出现图片链接 */
  function stripImageMarkdown(text: string): string {
    return text
      .replace(/!\[[^\]]*\]\([^)]*\)\s*/g, '')
      .replace(/\n{3,}/g, '\n\n')
      .trim()
  }
  const isEmpty = computed(
    () =>
      !displayContent.value &&
      outlineItems.value.length === 0 &&
      imageItems.value.length === 0 &&
      !props.errorMessage,
  )
</script>

<template>
  <a-card :bordered="false" class="article-preview">
    <a-alert
      v-if="errorMessage"
      type="error"
      show-icon
      :message="errorMessage"
      class="alert"
    />

    <h2 class="title">{{ displayTitle }}</h2>
    <p v-if="subTitle" class="subtitle">{{ subTitle }}</p>

    <div v-if="topic || status" class="meta">
      <a-space wrap>
        <a-tag v-if="topic" color="blue">选题：{{ topic }}</a-tag>
        <a-tag v-if="styleText" color="purple">{{ styleText }}</a-tag>
        <a-tag v-if="status" :color="statusMeta.color">{{ statusMeta.text }}</a-tag>
      </a-space>
    </div>

    <img v-if="coverImage" :src="coverImage" alt="封面图" class="cover" />

    <section v-if="outlineItems.length" class="block">
      <h3 class="block-title">大纲</h3>
      <ol class="outline">
        <li v-for="item in outlineItems" :key="item.section">
          <strong>{{ item.title }}</strong>
          <ul v-if="(item.points ?? []).length" class="points">
            <li v-for="(point, index) in item.points" :key="index">{{ point }}</li>
          </ul>
        </li>
      </ol>
    </section>

    <section v-if="imageItems.length" class="block">
      <h3 class="block-title">配图</h3>
      <div class="images">
        <a-image
          v-for="image in imageItems"
          :key="`${image.position}-${image.url}`"
          :src="image.url"
          :width="180"
        />
      </div>
    </section>

    <section v-if="displayContent" class="block">
      <h3 class="block-title">正文</h3>
      <MarkdownBody :content="displayContent" :font-size="contentFontSize" />
    </section>

    <a-empty v-if="isEmpty" description="暂无内容" />
  </a-card>
</template>

<style scoped>
  .article-preview {
    margin-top: 16px;
  }

  .alert {
    margin-bottom: 16px;
  }

  .title {
    margin: 0 0 8px;
    font-size: 24px;
    color: rgba(0, 0, 0, 0.88);
  }

  .subtitle {
    margin: 0 0 12px;
    color: rgba(0, 0, 0, 0.55);
    font-size: 15px;
  }

  .meta {
    /* 标签和下方封面图之间的留白，避免贴在一起 */
    margin-bottom: 28px;
  }

  .cover {
    display: block;
    width: 100%;
    max-height: 360px;
    object-fit: cover;
    border-radius: 8px;
    margin-bottom: 16px;
  }

  .block {
    margin-top: 20px;
  }

  .block-title {
    font-size: 16px;
    margin: 0 0 10px;
    color: rgba(0, 0, 0, 0.88);
  }

  .outline {
    margin: 0;
    padding-left: 22px;
    /* 与脚本里的 OUTLINE_FONT_SIZE 保持一致 */
    font-size: 14px;
    line-height: 1.9;
  }

  .points {
    margin: 4px 0 8px;
    padding-left: 18px;
    color: rgba(0, 0, 0, 0.65);
  }

  .images {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
  }
</style>
