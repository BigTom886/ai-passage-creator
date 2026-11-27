import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/stores/user'
import BasicLayout from '@/layouts/BasicLayout.vue'

/**
 * 路由表
 * - 主站页面挂在 BasicLayout 下，带顶部导航与页脚
 * - 登录 / 注册为独立页面，不显示导航栏
 */
export const routes: RouteRecordRaw[] = [
  {
    path: '/',
    component: BasicLayout,
    children: [
      {
        path: '',
        name: '主页',
        component: () => import('@/pages/HomePage.vue'),
        meta: { title: '主页' },
      },
      {
        path: 'passage',
        name: 'AI 创作',
        component: () => import('@/pages/passage/PassageListPage.vue'),
        meta: { title: 'AI 创作', requiresLogin: true },
      },
      {
        path: 'passage/edit',
        name: 'AI 文章创作',
        // 人工确认流程页：标题 → 大纲 → 正文 → 配图，每一步都由用户改完再确认
        component: () => import('@/pages/passage/ArticleCreateFlowPage.vue'),
        meta: { title: 'AI 文章创作', requiresLogin: true },
      },
      {
        path: 'passage/detail/:taskId',
        name: '文章详情',
        component: () => import('@/pages/passage/ArticleDetailPage.vue'),
        meta: { title: '文章详情', requiresLogin: true },
      },
      {
        path: 'passage/full/:taskId',
        name: '完整文章',
        component: () => import('@/pages/passage/ArticleFullPage.vue'),
        meta: { title: '完整文章', requiresLogin: true },
      },
      {
        path: 'vip',
        name: '会员中心',
        component: () => import('@/pages/user/VipCenterPage.vue'),
        meta: { title: '会员中心', requiresLogin: true },
      },
      {
        path: 'admin/stats',
        name: '数据统计',
        component: () => import('@/pages/admin/StatsPage.vue'),
        meta: { title: '数据统计', requiresLogin: true },
      },
      {
        path: 'admin/userManage',
        name: '用户管理',
        component: () => import('@/pages/admin/UserManagePage.vue'),
        meta: { title: '用户管理', requiresLogin: true },
      },
    ],
  },
  {
    path: '/user/login',
    name: '用户登录',
    component: () => import('@/pages/user/LoginPage.vue'),
    meta: { title: '用户登录' },
  },
  {
    path: '/user/register',
    name: '用户注册',
    component: () => import('@/pages/user/RegisterPage.vue'),
    meta: { title: '用户注册' },
  },
  {
    path: '/:pathMatch(.*)*',
    name: '404',
    component: () => import('@/pages/NotFoundPage.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

/** 设置页面标题 */
router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  document.title = title ? `${title} · AI 段落创作` : 'AI 段落创作'
})

/** 登录校验：需要登录的页面未登录时跳转登录页 */
router.beforeEach((to) => {
  if (!to.meta.requiresLogin) {
    return true
  }
  const userStore = useUserStore()
  if (userStore.isLogin) {
    return true
  }
  return {
    path: '/user/login',
    query: { redirect: to.fullPath },
  }
})

export default router
