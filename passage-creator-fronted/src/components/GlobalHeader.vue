<script setup lang="ts">
  import { computed } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import {
    BarChartOutlined,
    CrownOutlined,
    DownOutlined,
    EditOutlined,
    HistoryOutlined,
    HomeOutlined,
    SettingOutlined,
  } from '@ant-design/icons-vue'
  import { useUserStore } from '@/stores/user'

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()

  /** 导航菜单：用户管理仅管理员可见 */
  const menuItems = computed(() => {
    const items = [
      { key: '/', label: '首页', icon: HomeOutlined },
      { key: '/passage/edit', label: '创作', icon: EditOutlined },
      { key: '/passage', label: '历史', icon: HistoryOutlined },
      { key: '/vip', label: '会员', icon: CrownOutlined },
    ]
    if (userStore.isAdmin) {
      items.push({ key: '/admin/stats', label: '统计', icon: BarChartOutlined })
      items.push({ key: '/admin/userManage', label: '管理', icon: SettingOutlined })
    }
    return items
  })

  /** 高亮当前所在菜单：详情 / 完整文章等子页面归到「历史」 */
  const selectedKeys = computed(() => {
    if (route.path === '/passage/edit') {
      return ['/passage/edit']
    }
    if (route.path.startsWith('/passage')) {
      return ['/passage']
    }
    if (route.path.startsWith('/vip')) {
      return ['/vip']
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
    <router-link to="/" class="logo">
      <span class="logo-icon">✍️</span>
      <span class="logo-text">AI 文章创作器</span>
    </router-link>

    <a-menu
      mode="horizontal"
      :selected-keys="selectedKeys"
      class="header-menu"
      @click="handleMenuClick"
    >
      <a-menu-item v-for="item in menuItems" :key="item.key">
        <component :is="item.icon" class="menu-icon" />
        {{ item.label }}
      </a-menu-item>
    </a-menu>

    <div class="header-right">
      <template v-if="userStore.isLogin">
        <a-dropdown>
          <span class="user-trigger">
            <a-avatar :size="28" :style="{ backgroundColor: userStore.isVip ? '#fa8c16' : '#52c41a' }">
              {{ userStore.displayName.charAt(0) }}
            </a-avatar>
            <span class="user-name">{{ userStore.displayName }}</span>
            <a-tag v-if="userStore.isVip" color="gold" class="vip-tag">VIP</a-tag>
            <DownOutlined />
          </span>
          <template #overlay>
            <a-menu>
              <a-menu-item key="passage" @click="router.push('/passage')">我的创作</a-menu-item>
              <a-menu-item key="vip" @click="router.push('/vip')">会员中心</a-menu-item>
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
    gap: 24px;
    height: 64px;
    padding: 0 32px;
    background: #fff;
    border-bottom: 1px solid #f0f0f0;
    box-shadow: none;
    position: sticky;
    top: 0;
    z-index: 10;
  }

  .logo {
    flex: none;
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 17px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
    white-space: nowrap;
  }

  .logo:hover {
    color: #52c41a;
  }

  .logo-icon {
    font-size: 18px;
  }

  .header-menu {
    flex: 1;
    display: flex;
    align-items: center;
    justify-content: center;
    height: 64px;
    line-height: 64px;
    border-bottom: none;
    background: transparent;
  }

  /* 去掉 antd 横向菜单默认的底部指示条，改用浅绿胶囊高亮 */
  .header-menu :deep(.ant-menu-item::after) {
    display: none;
  }

  /* 限制高度，避免选中态的浅绿背景溢出白色导航栏 */
  .header-menu :deep(.ant-menu-item) {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    height: 34px;
    margin: 0 4px;
    padding: 0 14px;
    line-height: 34px;
    border-radius: 8px;
    color: rgba(0, 0, 0, 0.65);
  }

  .header-menu :deep(.ant-menu-item-selected) {
    color: #52c41a;
    background: #f6ffed;
  }

  .menu-icon {
    font-size: 14px;
  }

  .header-right {
    flex: none;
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

  .vip-tag {
    margin: 0;
    font-size: 11px;
    line-height: 18px;
    padding: 0 6px;
  }
</style>
