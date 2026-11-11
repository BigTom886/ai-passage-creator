import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'

import Antd from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'
import 'dayjs/locale/zh-cn'
import '@/access'
import { useUserStore } from '@/stores/user'


const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)
app.use(Antd)

app.mount('#app')

// 启动时校验本地缓存的登录态：会话有效则同步最新用户信息，否则清除缓存
const userStore = useUserStore(pinia)
if (userStore.isLogin) {
  userStore.refreshLoginUser()
}
