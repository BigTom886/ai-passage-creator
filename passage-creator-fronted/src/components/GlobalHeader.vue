<script setup lang="ts">
  import { computed } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { DownOutlined } from '@ant-design/icons-vue'
  import { useUserStore } from '@/stores/user'

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()

  /** 导航菜单：用户管理仅管理员可见 */
  const menuItems = computed(() => {
    const items = [
      { key: '/', label: '主页' },
      { key: '/passage', label: 'AI 创作' },
    ]
    if (userStore.isAdmin) {
      items.push({ key: '/admin/userManage', label: '用户管理' })
    }
    return items
  })

  /** 高亮当前所在菜单：/passage/detail 等子页面也归到「AI 创作」 */
  const selectedKeys = computed(() => {
    if (route.path.startsWith('/passage')) {
      return ['/passage']
    }
    return [route.path]
  })

  function handleMenuClick({ key }: { key: string }) {
    if (key !== route.path) {
      router.push(key)
    }
  }

  async function handleLogout() {
    await userStore.logout()
    router.push('/user/login')
  }
</script>

<template>
  <a-layout-header class="global-header">
    <div class="header-left">
      <router-link to="/" class="logo">
        <span class="logo-icon">✍️</span>
        <span class="logo-text">AI 段落创作</span>
      </router-link>

      <a-menu
        mode="horizontal"
        :selected-keys="selectedKeys"
        class="header-menu"
        @click="handleMenuClick"
      >
        <a-menu-item v-for="item in menuItems" :key="item.key">
          {{ item.label }}
        </a-menu-item>
      </a-menu>
    </div>

    <div class="header-right">
      <template v-if="userStore.isLogin">
        <a-dropdown>
          <span class="user-trigger">
            <a-avatar :size="28" style="background-color: #1677ff">
              {{ userStore.displayName.charAt(0) }}
            </a-avatar>
            <span class="user-name">{{ userStore.displayName }}</span>
            <DownOutlined />
          </span>
          <template #overlay>
            <a-menu>
              <a-menu-item key="passage" @click="router.push('/passage')">我的创作</a-menu-item>
              <a-menu-item key="logout" @click="handleLogout">退出登录</a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
      </template>
      <template v-else>
        <a-button type="text" @click="router.push('/user/login')">登录</a-button>
        <a-button type="primary" @click="router.push('/user/register')">注册</a-button>
      </template>
    </div>
  </a-layout-header>
</template>

<style scoped>
  .global-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 24px;
    background: #fff;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
    position: sticky;
    top: 0;
    z-index: 10;
  }

  .header-left {
    display: flex;
    align-items: center;
    gap: 32px;
    height: 100%;
  }

  .logo {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 18px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
    white-space: nowrap;
  }

  .header-menu {
    border-bottom: none;
    line-height: 62px;
  }

  .header-right {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  .user-trigger {
    display: flex;
    align-items: center;
    gap: 8px;
    cursor: pointer;
    outline: none;
  }

  .user-name {
    font-size: 14px;
    color: rgba(0, 0, 0, 0.88);
  }
</style>
