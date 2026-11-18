<script setup lang="ts">
  import { computed } from 'vue'
  import { renderMarkdown } from '@/utils/markdown'

  const props = withDefaults(defineProps<{ content?: string }>(), {
    content: '',
  })

  const rendered = computed(() => renderMarkdown(props.content))
</script>

<template>
  <!-- eslint-disable-next-line vue/no-v-html -->
  <div class="markdown-body" v-html="rendered"></div>
</template>

<style scoped>
  .markdown-body {
    line-height: 1.95;
    color: rgba(0, 0, 0, 0.85);
    font-size: 17px;
    word-break: break-word;
  }

  .markdown-body :deep(h1),
  .markdown-body :deep(h2),
  .markdown-body :deep(h3) {
    margin: 32px 0 14px;
    color: rgba(0, 0, 0, 0.88);
  }

  .markdown-body :deep(h1) {
    font-size: 26px;
  }

  .markdown-body :deep(h2) {
    font-size: 23px;
  }

  .markdown-body :deep(h3) {
    font-size: 20px;
  }

  .markdown-body :deep(p) {
    margin: 0 0 18px;
    /* 中文排版：每个段落首行缩进两个字符 */
    text-indent: 2em;
  }

  /* 列表项里的段落不缩进，否则会破坏列表对齐 */
  .markdown-body :deep(li p) {
    text-indent: 0;
  }

  .markdown-body :deep(ul),
  .markdown-body :deep(ol) {
    padding-left: 24px;
    margin: 0 0 14px;
  }

  .markdown-body :deep(li) {
    margin: 4px 0;
  }

  .markdown-body :deep(img) {
    display: block;
    width: 100%;
    /* 限制配图宽度并居中，避免一张图占满整屏、压过正文 */
    max-width: 620px;
    height: auto;
    margin: 20px auto;
    border-radius: 8px;
  }

  /* Iconify 图标是 64px 的矢量小图，按原始尺寸展示，避免被拉伸成整宽配图 */
  .markdown-body :deep(img[src*="iconify"]) {
    width: 64px;
    margin: 10px 0;
    border-radius: 0;
  }

  .markdown-body :deep(blockquote) {
    margin: 0 0 14px;
    padding: 8px 16px;
    border-left: 4px solid #d9d9d9;
    color: rgba(0, 0, 0, 0.55);
    background: #fafafa;
  }

  .markdown-body :deep(code) {
    padding: 2px 6px;
    background: #f5f5f5;
    border-radius: 4px;
    font-size: 0.92em;
  }

  .markdown-body :deep(pre) {
    padding: 12px 16px;
    background: #fafafa;
    border-radius: 8px;
    overflow-x: auto;
  }

  .markdown-body :deep(pre code) {
    padding: 0;
    background: none;
  }

  .markdown-body :deep(a) {
    color: #1677ff;
  }
</style>
