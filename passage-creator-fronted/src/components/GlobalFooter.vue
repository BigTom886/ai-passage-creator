<template>
  <a-layout-footer class="global-footer">
    <span>AI 段落创作 · 基于 Spring Boot 3 + Vue 3</span>
    <a-divider type="vertical" />
    <a-space :size="16">
      <a href="https://github.com/" target="_blank" rel="noopener">项目仓库</a>
      <a href="/api/doc.html" target="_blank" rel="noopener">接口文档</a>
    </a-space>
  </a-layout-footer>
</template>

<style scoped>
  .global-footer {
    text-align: center;
    background: #fff;
    color: rgba(0, 0, 0, 0.45);
    padding: 16px 0;
  }
</style>
