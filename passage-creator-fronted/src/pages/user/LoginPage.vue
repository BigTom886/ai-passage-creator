<script setup lang="ts">
  import { reactive, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import { useUserStore } from '@/stores/user'

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()

  const form = reactive({
    userAccount: '',
    userPassword: '',
  })

  const loading = ref(false)

  async function handleSubmit() {
    if (!form.userAccount || !form.userPassword) {
      message.warning('请输入账号和密码')
      return
    }
    loading.value = true
    try {
      const user = await userStore.login(form.userAccount, form.userPassword)
      message.success(`欢迎回来，${user.userName || user.userAccount}`)
      const redirect = route.query.redirect
      router.push(typeof redirect === 'string' && redirect ? redirect : '/')
    } catch (error) {
      message.error(error instanceof Error ? error.message : '登录失败，请稍后重试')
    } finally {
      loading.value = false
    }
  }
</script>

<template>
  <div class="auth-page">
    <a-card class="auth-card" :bordered="false">
      <h2 class="auth-title">账号登录</h2>
      <p class="auth-subtitle">登录后可同步你的全部 AI 创作</p>

      <a-form layout="vertical" @submit.prevent="handleSubmit">
        <a-form-item label="账号">
          <a-input
            v-model:value="form.userAccount"
            placeholder="请输入账号"
            size="large"
            autocomplete="username"
            @press-enter="handleSubmit"
          />
        </a-form-item>
        <a-form-item label="密码">
          <a-input-password
            v-model:value="form.userPassword"
            placeholder="请输入密码"
            size="large"
            autocomplete="current-password"
            @press-enter="handleSubmit"
          />
        </a-form-item>
        <a-button type="primary" size="large" block :loading="loading" @click="handleSubmit">
          登录
        </a-button>
      </a-form>

      <div class="auth-footer">
        还没有账号？
        <router-link to="/user/register">立即注册</router-link>
      </div>
    </a-card>
  </div>
</template>

<style scoped>
  .auth-page {
    min-height: 100vh;
    display: flex;
    align-items: center;
    justify-content: center;
    background: linear-gradient(135deg, #e6f4ff 0%, #f0f5ff 100%);
    padding: 24px;
  }

  .auth-card {
    width: 100%;
    max-width: 400px;
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.08);
  }

  .auth-title {
    margin: 0 0 4px;
    font-size: 22px;
    color: rgba(0, 0, 0, 0.88);
  }

  .auth-subtitle {
    margin: 0 0 24px;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }

  .auth-footer {
    margin-top: 16px;
    text-align: center;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }
</style>
