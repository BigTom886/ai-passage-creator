<script setup lang="ts">
  import { onMounted, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import api from '@/api'
  import { useUserStore } from '@/stores/user'

  const router = useRouter()
  const userStore = useUserStore()

  /** 后端健康检查结果，验证 openapi2ts 生成的 service 是否可用 */
  const health = ref('检查中...')
  const healthError = ref(false)

  const features = [
    {
      icon: '✨',
      title: 'AI 辅助写作',
      desc: '输入提示词，一键生成段落初稿，再手动打磨润色。',
    },
    {
      icon: '📚',
      title: '段落管理',
      desc: '所有创作按列表沉淀，支持搜索、编辑与批量删除。',
    },
    {
      icon: '🔐',
      title: '账号体系',
      desc: '注册登录后即可同步创作记录，多端通用。',
    },
  ]

  onMounted(async () => {
    try {
      const res = await api.healthController.healthCheck()
      health.value = res?.data?.data ?? 'ok'
    } catch {
      health.value = '后端未启动或接口不可用'
      healthError.value = true
    }
  })

  function goCreate() {
    if (userStore.isLogin) {
      router.push('/passage/edit')
    } else {
      router.push({ path: '/user/login', query: { redirect: '/passage/edit' } })
    }
  }

  function goVip() {
    if (userStore.isLogin) {
      router.push('/vip')
    } else {
      router.push({ path: '/user/login', query: { redirect: '/vip' } })
    }
  }
</script>

<template>
  <div class="home">
    <a-card class="hero" :bordered="false">
      <h1 class="hero-title">AI 段落创作平台</h1>
      <p class="hero-desc">
        写下提示词，让 AI 帮你把想法变成成型的段落；<br />
        所有创作自动保存，随时检索、二次编辑。
      </p>
      <a-space size="middle">
        <a-button type="primary" size="large" @click="goCreate">开始创作</a-button>
        <a-button size="large" @click="router.push('/user/login')">登录账号</a-button>
      </a-space>
      <div class="hero-health">
        <a-tag :color="healthError ? 'red' : 'green'">后端状态：{{ health }}</a-tag>
        <span class="hint">该状态来自 openapi2ts 自动生成的接口调用</span>
      </div>
    </a-card>

    <!-- 会员推广入口 -->
    <a-card class="vip-banner" :bordered="false">
      <div class="vip-banner-main">
        <div class="vip-banner-info">
          <h2 class="vip-banner-title">👑 升级永久会员</h2>
          <p class="vip-banner-desc">
            一次付费，永久解锁无限 AI 创作、全部配图方式与一键导出。
          </p>
        </div>
        <div class="vip-banner-action">
          <div class="vip-price">
            <span class="vip-price-symbol">$</span>
            <span class="vip-price-value">199</span>
            <span class="vip-price-unit">/ 永久</span>
          </div>
          <a-button type="primary" size="large" @click="goVip">
            {{ userStore.isVip ? '进入会员中心' : '立即开通' }}
          </a-button>
        </div>
      </div>
    </a-card>

    <a-row :gutter="16" class="features">
      <a-col v-for="item in features" :key="item.title" :xs="24" :sm="12" :lg="8">
        <a-card class="feature-card" :bordered="false" hoverable>
          <div class="feature-icon">{{ item.icon }}</div>
          <h3 class="feature-title">{{ item.title }}</h3>
          <p class="feature-desc">{{ item.desc }}</p>
        </a-card>
      </a-col>
    </a-row>
  </div>
</template>

<style scoped>
  .home {
    max-width: 1080px;
    margin: 0 auto;
  }

  .hero {
    text-align: center;
    padding: 48px 24px;
    background: linear-gradient(135deg, #e6f4ff 0%, #f0f5ff 100%);
    margin-bottom: 24px;
  }

  .hero-title {
    font-size: 32px;
    margin: 0 0 16px;
    color: rgba(0, 0, 0, 0.88);
  }

  .hero-desc {
    font-size: 16px;
    line-height: 1.8;
    color: rgba(0, 0, 0, 0.55);
    margin-bottom: 24px;
  }

  .hero-health {
    margin-top: 24px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .hint {
    margin-left: 8px;
  }

  .vip-banner {
    background: linear-gradient(135deg, #fff7e6 0%, #fff1f0 55%, #f6ffed 100%);
    margin-bottom: 24px;
  }

  .vip-banner-main {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    flex-wrap: wrap;
  }

  .vip-banner-title {
    margin: 0 0 6px;
    font-size: 20px;
    color: rgba(0, 0, 0, 0.88);
  }

  .vip-banner-desc {
    margin: 0;
    color: rgba(0, 0, 0, 0.55);
  }

  .vip-banner-action {
    display: flex;
    align-items: center;
    gap: 20px;
  }

  .vip-price {
    display: flex;
    align-items: baseline;
    color: #fa8c16;
  }

  .vip-price-symbol {
    font-size: 16px;
    font-weight: 600;
  }

  .vip-price-value {
    font-size: 32px;
    font-weight: 700;
    line-height: 1;
  }

  .vip-price-unit {
    margin-left: 4px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .features {
    margin-top: 8px;
  }

  .feature-card {
    height: 100%;
    text-align: center;
  }

  .feature-icon {
    font-size: 36px;
    margin-bottom: 12px;
  }

  .feature-title {
    font-size: 16px;
    margin: 0 0 8px;
    color: rgba(0, 0, 0, 0.88);
  }

  .feature-desc {
    color: rgba(0, 0, 0, 0.45);
    margin: 0;
    line-height: 1.7;
  }
</style>
