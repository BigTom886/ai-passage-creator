<script setup lang="ts">
  import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
  import type { Component } from 'vue'
  import * as echarts from 'echarts/core'
  import { BarChart, GaugeChart, LineChart, PieChart } from 'echarts/charts'
  import {
    GraphicComponent,
    GridComponent,
    LegendComponent,
    TooltipComponent,
  } from 'echarts/components'
  import { CanvasRenderer } from 'echarts/renderers'
  import { message } from 'ant-design-vue'
  import {
    CheckCircleOutlined,
    ClockCircleOutlined,
    FileTextOutlined,
    ReloadOutlined,
    RiseOutlined,
    TeamOutlined,
    UserOutlined,
  } from '@ant-design/icons-vue'
  import { articleStatusMeta } from '@/constants/article'
  import { getAdminStats } from '@/service/stats'
  import type { AdminStats } from '@/types/stats'

  // 按需注册：只打包统计页用到的图表、组件和渲染器
  echarts.use([
    BarChart,
    LineChart,
    PieChart,
    GaugeChart,
    GridComponent,
    TooltipComponent,
    LegendComponent,
    GraphicComponent,
    CanvasRenderer,
  ])

  const COLORS = {
    green: '#52c41a',
    blue: '#1677ff',
    orange: '#fa8c16',
    red: '#ff4d4f',
    purple: '#722ed1',
    gray: '#8c8c8c',
  }

  /** 状态对应的图表颜色，与文章状态标签语义保持一致 */
  const STATUS_COLORS: Record<string, string> = {
    COMPLETED: COLORS.green,
    PROCESSING: COLORS.blue,
    WAITING: COLORS.orange,
    PENDING: COLORS.gray,
    FAILED: COLORS.red,
  }

  const loading = ref(false)
  const stats = ref<AdminStats | null>(null)

  const overview = computed(() => stats.value?.overview)

  interface StatCard {
    label: string
    value: number
    suffix?: string
    precision?: number
    foot: string
    color: string
    bg: string
    icon: Component
  }

  const statCards = computed<StatCard[]>(() => {
    const o = overview.value
    return [
      {
        label: '总创作数',
        value: o?.totalArticles ?? 0,
        foot: `已完成 ${o?.completedArticles ?? 0} · 失败 ${o?.failedArticles ?? 0}`,
        color: COLORS.blue,
        bg: '#e6f4ff',
        icon: FileTextOutlined,
      },
      {
        label: '今日创作',
        value: o?.todayArticles ?? 0,
        foot: `进行中 ${o?.processingArticles ?? 0} 篇`,
        color: COLORS.green,
        bg: '#f6ffed',
        icon: RiseOutlined,
      },
      {
        label: '成功率',
        value: o?.successRate ?? 0,
        suffix: '%',
        precision: 1,
        foot: '已完成 /（已完成 + 失败）',
        color: COLORS.green,
        bg: '#f6ffed',
        icon: CheckCircleOutlined,
      },
      {
        label: '今日活跃用户',
        value: o?.todayActiveUsers ?? 0,
        foot: `近 7 天活跃 ${o?.weekActiveUsers ?? 0} 人`,
        color: COLORS.orange,
        bg: '#fff7e6',
        icon: UserOutlined,
      },
      {
        label: '总用户数',
        value: o?.totalUsers ?? 0,
        foot: `今日新增 ${o?.todayNewUsers ?? 0} 人`,
        color: COLORS.purple,
        bg: '#f9f0ff',
        icon: TeamOutlined,
      },
      {
        label: '进行中任务',
        value: o?.processingArticles ?? 0,
        foot: '排队 / 生成 / 待确认',
        color: COLORS.blue,
        bg: '#e6f4ff',
        icon: ClockCircleOutlined,
      },
    ]
  })

  /** ---------- 图表 ---------- */
  const trendEl = ref<HTMLDivElement | null>(null)
  const statusEl = ref<HTMLDivElement | null>(null)
  const activityEl = ref<HTMLDivElement | null>(null)
  const rateEl = ref<HTMLDivElement | null>(null)
  const topUserEl = ref<HTMLDivElement | null>(null)

  let trendChart: echarts.EChartsType | null = null
  let statusChart: echarts.EChartsType | null = null
  let activityChart: echarts.EChartsType | null = null
  let rateChart: echarts.EChartsType | null = null
  let topUserChart: echarts.EChartsType | null = null

  function chartInstances(): echarts.EChartsType[] {
    return [trendChart, statusChart, activityChart, rateChart, topUserChart].filter(
      (chart): chart is echarts.EChartsType => chart !== null,
    )
  }

  function buildTrendOption(): echarts.EChartsCoreOption {
    const trend = stats.value?.trend ?? []
    return {
      color: [COLORS.green, COLORS.blue, COLORS.orange],
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      legend: { data: ['创作数', '成功数', '活跃用户'], top: 0, itemWidth: 12, itemHeight: 8 },
      grid: { left: 10, right: 16, top: 42, bottom: 6, containLabel: true },
      xAxis: {
        type: 'category',
        data: trend.map((point) => point.date.slice(5)),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#e8e8e8' } },
        axisLabel: { color: '#8c8c8c' },
      },
      yAxis: [
        {
          type: 'value',
          name: '篇',
          minInterval: 1,
          nameTextStyle: { color: '#8c8c8c' },
          axisLabel: { color: '#8c8c8c' },
          splitLine: { lineStyle: { color: '#f0f0f0' } },
        },
        {
          type: 'value',
          name: '人',
          minInterval: 1,
          nameTextStyle: { color: '#8c8c8c' },
          axisLabel: { color: '#8c8c8c' },
          splitLine: { show: false },
        },
      ],
      series: [
        {
          name: '创作数',
          type: 'bar',
          barMaxWidth: 18,
          data: trend.map((point) => point.articleCount),
          itemStyle: { borderRadius: [4, 4, 0, 0] },
        },
        {
          name: '成功数',
          type: 'bar',
          barMaxWidth: 18,
          data: trend.map((point) => point.successCount),
          itemStyle: { borderRadius: [4, 4, 0, 0] },
        },
        {
          name: '活跃用户',
          type: 'line',
          yAxisIndex: 1,
          smooth: true,
          symbolSize: 6,
          data: trend.map((point) => point.activeUsers),
        },
      ],
    }
  }

  function buildStatusOption(): echarts.EChartsCoreOption {
    const distribution = stats.value?.statusDistribution ?? []
    const total = distribution.reduce((sum, item) => sum + item.statusCount, 0)
    const data = distribution
      .filter((item) => item.statusCount > 0)
      .map((item) => ({
        name: articleStatusMeta(item.status).text,
        value: item.statusCount,
        itemStyle: { color: STATUS_COLORS[item.status] ?? COLORS.gray },
      }))

    return {
      tooltip: { trigger: 'item', formatter: '{b}<br/>{c} 篇（{d}%）' },
      legend: {
        bottom: 0,
        icon: 'circle',
        itemWidth: 8,
        itemHeight: 8,
        textStyle: { color: '#595959', fontSize: 12 },
      },
      series: [
        {
          type: 'pie',
          radius: ['42%', '68%'],
          center: ['50%', '44%'],
          avoidLabelOverlap: true,
          itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 6 },
          label: { show: true, formatter: '{d}%', fontSize: 12 },
          data,
        },
      ],
      graphic:
        total === 0
          ? [
              {
                type: 'text',
                left: 'center',
                top: 'middle',
                style: { text: '暂无数据', fill: '#bfbfbf', fontSize: 13 },
              },
            ]
          : [],
    }
  }

  function buildActivityOption(): echarts.EChartsCoreOption {
    const trend = stats.value?.trend ?? []
    return {
      color: [COLORS.orange, COLORS.blue],
      tooltip: { trigger: 'axis' },
      legend: { data: ['活跃用户', '新增用户'], top: 0, itemWidth: 12, itemHeight: 8 },
      grid: { left: 10, right: 16, top: 42, bottom: 6, containLabel: true },
      xAxis: {
        type: 'category',
        data: trend.map((point) => point.date.slice(5)),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#e8e8e8' } },
        axisLabel: { color: '#8c8c8c' },
      },
      yAxis: {
        type: 'value',
        name: '人',
        minInterval: 1,
        nameTextStyle: { color: '#8c8c8c' },
        axisLabel: { color: '#8c8c8c' },
        splitLine: { lineStyle: { color: '#f0f0f0' } },
      },
      series: [
        {
          name: '活跃用户',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          areaStyle: { opacity: 0.12 },
          data: trend.map((point) => point.activeUsers),
        },
        {
          name: '新增用户',
          type: 'bar',
          barMaxWidth: 16,
          data: trend.map((point) => point.newUsers),
          itemStyle: { borderRadius: [4, 4, 0, 0] },
        },
      ],
    }
  }

  function buildRateOption(): echarts.EChartsCoreOption {
    const rate = overview.value?.successRate ?? 0
    const color = rate >= 80 ? COLORS.green : rate >= 60 ? COLORS.orange : COLORS.red
    return {
      series: [
        {
          type: 'gauge',
          startAngle: 210,
          endAngle: -30,
          min: 0,
          max: 100,
          progress: { show: true, width: 12, itemStyle: { color } },
          axisLine: { lineStyle: { width: 12, color: [[1, '#f0f0f0']] } },
          axisTick: { show: false },
          splitLine: { show: false },
          axisLabel: { show: false },
          pointer: { show: false },
          anchor: { show: false },
          title: {
            show: true,
            offsetCenter: [0, '32%'],
            fontSize: 12,
            color: '#8c8c8c',
          },
          detail: {
            valueAnimation: true,
            offsetCenter: [0, '0%'],
            fontSize: 26,
            fontWeight: 600,
            formatter: '{value}%',
            color,
          },
          data: [{ value: rate, name: '完成 / 已结束任务' }],
        },
      ],
    }
  }

  function buildTopUserOption(): echarts.EChartsCoreOption {
    const users = [...(stats.value?.topUsers ?? [])].reverse()
    return {
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 10, right: 36, top: 10, bottom: 6, containLabel: true },
      xAxis: {
        type: 'value',
        minInterval: 1,
        axisLabel: { color: '#8c8c8c' },
        splitLine: { lineStyle: { color: '#f0f0f0' } },
      },
      yAxis: {
        type: 'category',
        data: users.map((user) => user.userName || user.userAccount || `用户 ${user.userId}`),
        axisTick: { show: false },
        axisLine: { show: false },
        axisLabel: { color: '#595959', width: 90, overflow: 'truncate' },
      },
      series: [
        {
          type: 'bar',
          barMaxWidth: 16,
          data: users.map((user) => user.articleCount),
          itemStyle: { color: COLORS.green, borderRadius: [0, 4, 4, 0] },
          label: { show: true, position: 'right', color: '#595959' },
        },
      ],
      graphic:
        users.length === 0
          ? [
              {
                type: 'text',
                left: 'center',
                top: 'middle',
                style: { text: '暂无数据', fill: '#bfbfbf', fontSize: 13 },
              },
            ]
          : [],
    }
  }

  function renderCharts() {
    if (trendEl.value) {
      trendChart ??= echarts.init(trendEl.value)
      trendChart.setOption(buildTrendOption(), true)
    }
    if (statusEl.value) {
      statusChart ??= echarts.init(statusEl.value)
      statusChart.setOption(buildStatusOption(), true)
    }
    if (activityEl.value) {
      activityChart ??= echarts.init(activityEl.value)
      activityChart.setOption(buildActivityOption(), true)
    }
    if (rateEl.value) {
      rateChart ??= echarts.init(rateEl.value)
      rateChart.setOption(buildRateOption(), true)
    }
    if (topUserEl.value) {
      topUserChart ??= echarts.init(topUserEl.value)
      topUserChart.setOption(buildTopUserOption(), true)
    }
  }

  function handleResize() {
    chartInstances().forEach((chart) => chart.resize())
  }

  async function fetchStats() {
    loading.value = true
    try {
      stats.value = await getAdminStats()
      await nextTick()
      renderCharts()
    } catch (error) {
      message.error(error instanceof Error ? error.message : '统计数据加载失败')
    } finally {
      loading.value = false
    }
  }

  onMounted(() => {
    window.addEventListener('resize', handleResize)
    void fetchStats()
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', handleResize)
    chartInstances().forEach((chart) => chart.dispose())
  })
</script>

<template>
  <div class="page">
    <a-card :bordered="false" class="header-card">
      <div class="page-header">
        <div>
          <h2 class="page-title">数据统计</h2>
          <p class="page-sub">创作数量、成功率与用户活跃度，数据实时来自数据库</p>
        </div>
        <a-button :loading="loading" @click="fetchStats">
          <template #icon><ReloadOutlined /></template>
          刷新数据
        </a-button>
      </div>
    </a-card>

    <a-spin :spinning="loading">
      <a-row :gutter="[16, 16]" class="stat-row">
        <a-col v-for="card in statCards" :key="card.label" :xs="12" :sm="8" :lg="4">
          <a-card :bordered="false" class="stat-card">
            <div class="stat-top">
              <span class="stat-icon" :style="{ color: card.color, background: card.bg }">
                <component :is="card.icon" />
              </span>
              <span class="stat-label">{{ card.label }}</span>
            </div>
            <a-statistic
              :value="card.value"
              :suffix="card.suffix"
              :precision="card.precision"
              :value-style="{ fontSize: '26px', fontWeight: 600 }"
            />
            <div class="stat-foot">{{ card.foot }}</div>
          </a-card>
        </a-col>
      </a-row>

      <a-row :gutter="[16, 16]" class="chart-row">
        <a-col :xs="24" :lg="16">
          <a-card :bordered="false" title="创作趋势（近 14 天）" class="chart-card">
            <div ref="trendEl" class="chart chart-lg" />
          </a-card>
        </a-col>
        <a-col :xs="24" :lg="8">
          <a-card :bordered="false" title="任务状态分布" class="chart-card">
            <div ref="statusEl" class="chart chart-lg" />
          </a-card>
        </a-col>
      </a-row>

      <a-row :gutter="[16, 16]" class="chart-row">
        <a-col :xs="24" :lg="10">
          <a-card :bordered="false" title="用户活跃度" class="chart-card">
            <div ref="activityEl" class="chart chart-md" />
          </a-card>
        </a-col>
        <a-col :xs="24" :lg="5">
          <a-card :bordered="false" title="成功率" class="chart-card">
            <div ref="rateEl" class="chart chart-md" />
          </a-card>
        </a-col>
        <a-col :xs="24" :lg="9">
          <a-card :bordered="false" title="创作量 Top 10" class="chart-card">
            <div ref="topUserEl" class="chart chart-md" />
          </a-card>
        </a-col>
      </a-row>
    </a-spin>
  </div>
</template>

<style scoped>
  .page {
    max-width: 1240px;
    margin: 0 auto;
  }

  .header-card {
    margin-bottom: 16px;
  }

  .page-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    flex-wrap: wrap;
  }

  .page-title {
    margin: 0 0 4px;
    font-size: 22px;
    color: rgba(0, 0, 0, 0.88);
  }

  .page-sub {
    margin: 0;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }

  .stat-row {
    margin-bottom: 0;
  }

  .stat-card {
    height: 100%;
    border-radius: 12px;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.03);
  }

  .stat-card :deep(.ant-card-body) {
    padding: 16px;
  }

  .stat-top {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 10px;
  }

  .stat-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 28px;
    height: 28px;
    border-radius: 8px;
    font-size: 15px;
  }

  .stat-label {
    font-size: 13px;
    color: rgba(0, 0, 0, 0.55);
  }

  .stat-foot {
    margin-top: 6px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.4);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .chart-row {
    margin-top: 16px;
  }

  .chart-card {
    height: 100%;
    border-radius: 12px;
  }

  .chart {
    width: 100%;
  }

  .chart-lg {
    height: 340px;
  }

  .chart-md {
    height: 300px;
  }
</style>
