<script setup lang="ts">
  import { computed, onMounted, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import dayjs from 'dayjs'
  import { useUserStore } from '@/stores/user'
  import { USER_ROLE_VIP } from '@/constants/user'
  import {
    paymentStatusMeta,
    productTypeText,
    VIP_BENEFITS,
    VIP_PRODUCT,
    VIP_PURCHASE_TIPS,
  } from '@/constants/payment'
  import { createVipPaymentSession, getPaymentRecords, refundVip } from '@/service/payment'
  import type { PaymentRecord } from '@/types/payment'

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()

  /** 支付记录 */
  const records = ref<PaymentRecord[]>([])
  const recordsLoading = ref(false)

  /** 开通 / 退款状态 */
  const buying = ref(false)
  const refundOpen = ref(false)
  const refunding = ref(false)
  const refundReason = ref('')

  /** 支付回跳提示 */
  const paymentSuccess = ref(false)
  const paymentCancelled = ref(false)
  /** 支付成功回跳后，正在等待 Webhook 同步会员状态 */
  const confirming = ref(false)
  /** 轮询结束仍未同步到会员状态 */
  const upgradePending = ref(false)

  const isVip = computed(() => userStore.isVip)

  const vipTimeText = computed(() => {
    const time = userStore.vipTime
    return time ? dayjs(time).format('YYYY-MM-DD HH:mm') : '-'
  })

  /** 有成功支付记录才允许申请退款 */
  const hasRefundable = computed(() =>
    records.value.some((record) => record.status === 'SUCCEEDED'),
  )

  const columns = [
    { title: '时间', dataIndex: 'createTime', key: 'createTime', width: 170 },
    { title: '产品', dataIndex: 'productType', key: 'productType', width: 120 },
    { title: '金额', dataIndex: 'amount', key: 'amount', width: 100 },
    { title: '状态', dataIndex: 'status', key: 'status', width: 110 },
    { title: '备注', key: 'remark', ellipsis: true },
  ]

  function sleep(ms: number) {
    return new Promise((resolve) => setTimeout(resolve, ms))
  }

  async function fetchRecords() {
    recordsLoading.value = true
    try {
      records.value = (await getPaymentRecords()) ?? []
    } catch (error) {
      message.error(error instanceof Error ? error.message : '支付记录加载失败')
      records.value = []
    } finally {
      recordsLoading.value = false
    }
  }

  /**
   * 支付成功回跳后轮询会员状态。
   *
   * Stripe 的 `checkout.session.completed` 是异步通知，用户跳回本站时
   * Webhook 可能还没处理完，所以这里做有限次轮询，而不是只查一次。
   */
  async function waitForVipUpgrade(maxAttempts = 8, interval = 1500) {
    confirming.value = true
    upgradePending.value = false
    try {
      for (let attempt = 0; attempt < maxAttempts; attempt += 1) {
        const user = await userStore.refreshLoginUser()
        if (user?.userRole === USER_ROLE_VIP) {
          message.success('会员开通成功，欢迎加入！')
          break
        }
        if (attempt < maxAttempts - 1) {
          await sleep(interval)
        }
      }
      if (!userStore.isVip) {
        upgradePending.value = true
      }
      await fetchRecords()
    } finally {
      confirming.value = false
    }
  }

  async function refreshVipStatus() {
    confirming.value = true
    try {
      const user = await userStore.refreshLoginUser()
      await fetchRecords()
      if (user?.userRole === USER_ROLE_VIP) {
        upgradePending.value = false
        message.success('会员状态已同步')
      } else {
        message.info('暂未同步到会员状态，请稍后再试')
      }
    } finally {
      confirming.value = false
    }
  }

  async function handleBuy() {
    if (!userStore.isLogin) {
      router.push({ path: '/user/login', query: { redirect: '/vip' } })
      return
    }
    buying.value = true
    try {
      const url = await createVipPaymentSession()
      if (!url) {
        message.error('支付会话创建失败，请稍后重试')
        return
      }
      // 跳转到 Stripe 托管的收银台，支付完成后会回跳到 /vip?success=true
      window.location.href = url
    } catch (error) {
      message.error(error instanceof Error ? error.message : '创建支付会话失败')
    } finally {
      buying.value = false
    }
  }

  function openRefund() {
    refundReason.value = ''
    refundOpen.value = true
  }

  async function submitRefund() {
    refunding.value = true
    try {
      const success = await refundVip(refundReason.value)
      if (!success) {
        message.warning('退款未成功，请稍后重试')
        return
      }
      message.success('退款成功，会员身份已撤销')
      refundOpen.value = false
      await userStore.refreshLoginUser()
      await fetchRecords()
    } catch (error) {
      message.error(error instanceof Error ? error.message : '退款失败，请稍后重试')
    } finally {
      refunding.value = false
    }
  }

  function formatAmount(amount?: number | string) {
    const value = Number(amount ?? 0)
    if (!Number.isFinite(value)) {
      return '-'
    }
    return `${VIP_PRODUCT.currencySymbol}${value.toFixed(2)}`
  }

  function recordRemark(record: PaymentRecord) {
    if (record.status === 'REFUNDED') {
      return record.refundReason ? `退款原因：${record.refundReason}` : '已退款'
    }
    return record.description || '-'
  }

  onMounted(async () => {
    const success = route.query.success === 'true'
    const cancelled = route.query.cancelled === 'true'
    paymentSuccess.value = success
    paymentCancelled.value = cancelled

    // 清掉回跳参数，避免刷新页面时重复提示
    if (success || cancelled) {
      router.replace({ path: '/vip' })
    }

    await fetchRecords()

    if (success && !userStore.isVip) {
      await waitForVipUpgrade()
    }
  })
</script>

<template>
  <div class="page">
    <!-- 支付回跳提示 -->
    <a-alert
      v-if="paymentSuccess"
      type="success"
      show-icon
      class="notice"
      message="支付已完成"
      description="感谢你的支持！会员状态正在同步，通常几秒内即可生效。"
    />
    <a-alert
      v-if="paymentCancelled"
      type="warning"
      show-icon
      class="notice"
      message="支付已取消"
      description="你随时可以回到本页重新开通会员。"
    />
    <a-alert
      v-if="confirming"
      type="info"
      show-icon
      class="notice"
      message="正在确认支付结果…"
      description="Stripe 支付成功后，会员状态由 Webhook 异步同步，请稍候。"
    />
    <a-alert
      v-else-if="upgradePending && !isVip"
      type="warning"
      show-icon
      class="notice"
      message="会员状态尚未同步"
      description="支付可能仍在处理中。你可以稍后刷新页面，或点击下方「刷新会员状态」重试。"
    >
      <template #action>
        <a-button size="small" :loading="confirming" @click="refreshVipStatus">
          刷新会员状态
        </a-button>
      </template>
    </a-alert>

    <!-- 会员状态 / 购买卡片 -->
    <a-card class="vip-hero" :bordered="false">
      <div class="hero-main">
        <div class="hero-title">
          <span class="crown">👑</span>
          <div>
            <h1>AI 文章创作器 · 永久会员</h1>
            <p>
              {{
                isVip
                  ? '感谢支持，你已解锁全部高级功能。'
                  : '一次付费，永久解锁全部高级功能。'
              }}
            </p>
          </div>
        </div>

        <div class="hero-action">
          <!-- 已是会员 -->
          <template v-if="isVip">
            <a-tag color="gold" class="status-tag">永久会员</a-tag>
            <p class="vip-time">开通时间：{{ vipTimeText }}</p>
            <a-button
              danger
              ghost
              :disabled="!hasRefundable"
              :title="hasRefundable ? '退款后会员身份将被撤销' : '没有可退款的支付记录'"
              @click="openRefund"
            >
              申请退款
            </a-button>
          </template>

          <!-- 管理员无需购买 -->
          <template v-else-if="userStore.isAdmin">
            <a-tag color="red" class="status-tag">管理员</a-tag>
            <p class="vip-time">管理员账号拥有全部权限，无需开通会员。</p>
          </template>

          <!-- 未开通 -->
          <template v-else>
            <div class="price">
              <span class="price-symbol">{{ VIP_PRODUCT.currencySymbol }}</span>
              <span class="price-value">{{ VIP_PRODUCT.price }}</span>
              <span class="price-unit">/ 永久</span>
            </div>
            <a-button type="primary" size="large" :loading="buying" @click="handleBuy">
              立即开通会员
            </a-button>
          </template>
        </div>
      </div>
    </a-card>

    <!-- 会员权益 -->
    <a-row :gutter="16" class="benefits">
      <a-col v-for="item in VIP_BENEFITS" :key="item.title" :xs="24" :sm="12" :lg="6">
        <a-card :bordered="false" class="benefit-card">
          <div class="benefit-icon">{{ item.icon }}</div>
          <h3 class="benefit-title">{{ item.title }}</h3>
          <p class="benefit-desc">{{ item.desc }}</p>
        </a-card>
      </a-col>
    </a-row>

    <!-- 支付记录 -->
    <a-card :bordered="false" class="records-card">
      <template #title>支付记录</template>
      <template #extra>
        <a-button size="small" :loading="recordsLoading" @click="fetchRecords">刷新</a-button>
      </template>

      <a-table
        :columns="columns"
        :data-source="records"
        :loading="recordsLoading"
        row-key="id"
        :pagination="{ pageSize: 8, hideOnSinglePage: true }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'createTime'">
            <span v-if="record.createTime">
              {{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm') }}
            </span>
            <span v-else>-</span>
          </template>
          <template v-else-if="column.key === 'productType'">
            {{ productTypeText(record.productType) }}
          </template>
          <template v-else-if="column.key === 'amount'">
            {{ formatAmount(record.amount) }}
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="paymentStatusMeta(record.status).color">
              {{ paymentStatusMeta(record.status).text }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'remark'">
            {{ recordRemark(record) }}
          </template>
        </template>
        <template #emptyText>
          <a-empty description="暂无支付记录" />
        </template>
      </a-table>
    </a-card>

    <!-- 开通说明 -->
    <a-card
      v-if="!isVip && !userStore.isAdmin"
      :bordered="false"
      class="tips-card"
      title="开通说明"
    >
      <ul class="tips">
        <li v-for="tip in VIP_PURCHASE_TIPS" :key="tip">{{ tip }}</li>
      </ul>
    </a-card>

    <!-- 退款弹窗 -->
    <a-modal
      v-model:open="refundOpen"
      title="申请退款"
      :confirm-loading="refunding"
      ok-text="确认退款"
      cancel-text="取消"
      @ok="submitRefund"
    >
      <a-alert
        type="warning"
        show-icon
        class="refund-alert"
        message="退款成功后，会员身份将被立即撤销，已生成的文章不受影响。"
      />
      <a-form layout="vertical">
        <a-form-item label="退款原因（选填）">
          <a-textarea
            v-model:value="refundReason"
            placeholder="告诉我们退款的原因，帮助我们改进服务"
            :rows="3"
            :maxlength="200"
            show-count
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<style scoped>
  .page {
    max-width: 1080px;
    margin: 0 auto;
  }

  .notice {
    margin-bottom: 16px;
  }

  .vip-hero {
    background: linear-gradient(135deg, #fff7e6 0%, #fff1f0 55%, #f6ffed 100%);
    margin-bottom: 16px;
  }

  .hero-main {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    flex-wrap: wrap;
  }

  .hero-title {
    display: flex;
    align-items: center;
    gap: 16px;
  }

  .crown {
    font-size: 48px;
    line-height: 1;
  }

  .hero-title h1 {
    margin: 0 0 6px;
    font-size: 24px;
    color: rgba(0, 0, 0, 0.88);
  }

  .hero-title p {
    margin: 0;
    color: rgba(0, 0, 0, 0.55);
  }

  .hero-action {
    display: flex;
    flex-direction: column;
    align-items: flex-end;
    gap: 8px;
    text-align: right;
  }

  .status-tag {
    margin: 0;
    font-size: 14px;
    padding: 2px 12px;
  }

  .vip-time {
    margin: 0;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.55);
  }

  .price {
    display: flex;
    align-items: baseline;
    color: #fa8c16;
  }

  .price-symbol {
    font-size: 20px;
    font-weight: 600;
  }

  .price-value {
    font-size: 40px;
    font-weight: 700;
    line-height: 1;
  }

  .price-unit {
    margin-left: 4px;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }

  .benefits {
    margin-bottom: 16px;
  }

  .benefit-card {
    height: 100%;
  }

  .benefit-icon {
    font-size: 28px;
    margin-bottom: 8px;
  }

  .benefit-title {
    margin: 0 0 6px;
    font-size: 15px;
    color: rgba(0, 0, 0, 0.88);
  }

  .benefit-desc {
    margin: 0;
    font-size: 13px;
    line-height: 1.7;
    color: rgba(0, 0, 0, 0.45);
  }

  .records-card {
    margin-bottom: 16px;
  }

  .tips {
    margin: 0;
    padding-left: 20px;
    line-height: 2;
    color: rgba(0, 0, 0, 0.55);
  }

  .refund-alert {
    margin-bottom: 16px;
  }

  @media (max-width: 575px) {
    .hero-action {
      align-items: flex-start;
      text-align: left;
    }
  }
</style>
