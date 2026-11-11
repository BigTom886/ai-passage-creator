<script setup lang="ts">
  import { reactive, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import { userRegister } from '@/service/user'

  const router = useRouter()

  const form = reactive({
    userAccount: '',
    userPassword: '',
    confirmPassword: '',
  })

  const loading = ref(false)

  async function handleSubmit() {
    const account = form.userAccount.trim()
    if (!account || !form.userPassword) {
      message.warning('请输入账号和密码')
      return
    }
    // 与后端 UserServiceImpl.userRegister 的校验规则保持一致
    if (account.length < 4) {
      message.warning('账号长度不能少于 4 位')
      return
    }
    if (form.userPassword.length < 8) {
      message.warning('密码长度不能少于 8 位')
      return
    }
    if (form.userPassword !== form.confirmPassword) {
      message.warning('两次输入的密码不一致')
      return
    }
    loading.value = true
    try {
      const res = await userRegister({
        userAccount: account,
        userPassword: form.userPassword,
        checkPassword: form.confirmPassword,
      })
      const body = res.data
      if (body.code !== 0) {
        message.error(body.message || '注册失败，请稍后重试')
        return
      }
      message.success('注册成功，请登录')
      router.push('/user/login')
    } catch (error) {
      message.error(error instanceof Error ? error.message : '注册失败，请稍后重试')
    } finally {
      loading.value = false
    }
  }
</script>

<template>
  <div class="auth-page">
    <a-card class="auth-card" :bordered="false">
      <h2 class="auth-title">注册账号</h2>
      <p class="auth-subtitle">创建账号，开启你的 AI 创作之旅</p>

      <a-form layout="vertical" @submit.prevent="handleSubmit">
        <a-form-item label="账号">
          <a-input
            v-model:value="form.userAccount"
            placeholder="请输入账号"
            size="large"
            autocomplete="username"
          />
        </a-form-item>
        <a-form-item label="密码">
          <a-input-password
            v-model:value="form.userPassword"
            placeholder="请输入密码"
            size="large"
            autocomplete="new-password"
          />
        </a-form-item>
        <a-form-item label="确认密码">
          <a-input-password
            v-model:value="form.confirmPassword"
            placeholder="请再次输入密码"
            size="large"
            autocomplete="new-password"
            @press-enter="handleSubmit"
          />
        </a-form-item>
        <a-button type="primary" size="large" block :loading="loading" @click="handleSubmit">
          注册
        </a-button>
      </a-form>

      <div class="auth-footer">
        已有账号？
        <router-link to="/user/login">返回登录</router-link>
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
