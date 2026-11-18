<template>
  <a-layout class="basic-layout">
    <!-- 顶部导航栏 -->
    <GlobalHeader />
    <!-- 主要内容区域 -->
    <a-layout-content class="main-content">
      <router-view v-slot="{ Component }">
        <!-- 只缓存列表页（保留筛选和分页）；详情 / 完整文章 / 创作页每次进入都重新加载，
             否则 keep-alive 复用旧组件会一直显示上一次的文章 -->
        <keep-alive :include="['PassageListPage']">
          <component :is="Component" />
        </keep-alive>
      </router-view>
    </a-layout-content>

    <!-- 底部版权信息 -->
    <GlobalFooter />
  </a-layout>
</template>

<script setup lang="ts">
  import GlobalHeader from '@/components/GlobalHeader.vue'
  import GlobalFooter from '@/components/GlobalFooter.vue'
</script>

<style scoped>
  .basic-layout {
    background: none;
    min-height: 100vh;
  }

  .main-content {
    width: 100%;
    padding: 24px;
    background: none;
    margin: 0;
  }
</style>
