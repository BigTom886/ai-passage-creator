<script setup lang="ts">
  import { computed } from 'vue'
  import { BulbOutlined, CrownOutlined, StarOutlined } from '@ant-design/icons-vue'
  import { HOT_TOPICS, WRITING_TIPS } from '@/constants/article'

  const props = defineProps<{
    /** 配额总数 */
    quotaTotal: number
    /** 剩余可用次数 */
    quotaRemaining: number
  }>()

  const emit = defineEmits<{
    /** 点击热门选题，把选题回填到输入框 */
    (e: 'select-topic', topic: string): void
  }>()

  const quotaPercent = computed(() => {
    if (props.quotaTotal <= 0) {
      return 0
    }
    const percent = Math.round((props.quotaRemaining / props.quotaTotal) * 100)
    return Math.min(100, Math.max(0, percent))
  })
</script>

<template>
  <section class="insights">
    <a-card :bordered="false" class="panel quota-panel">
      <div class="panel-title">
        <CrownOutlined class="panel-icon" />
        <span>创作配额</span>
      </div>
      <div class="quota-value">
        <span class="quota-number">{{ quotaRemaining }}</span>
        <span class="quota-unit">次</span>
        <span class="quota-label">剩余可用</span>
      </div>
      <div class="quota-bar">
        <div class="quota-bar-inner" :style="{ width: `${quotaPercent}%` }" />
      </div>
    </a-card>

    <a-card :bordered="false" class="panel topics-panel">
      <div class="panel-title">
        <BulbOutlined class="panel-icon" />
        <span>热门选题</span>
      </div>
      <div class="topic-list">
        <button
          v-for="item in HOT_TOPICS"
          :key="item"
          type="button"
          class="topic-chip"
          @click="emit('select-topic', item)"
        >
          {{ item }}
        </button>
      </div>
    </a-card>

    <a-card :bordered="false" class="panel tips-panel">
      <div class="panel-title">
        <StarOutlined class="panel-icon" />
        <span>爆款技巧</span>
      </div>
      <ul class="tip-list">
        <li v-for="(tip, index) in WRITING_TIPS" :key="tip.title" class="tip-item">
          <span class="tip-index">{{ index + 1 }}</span>
          <span class="tip-title">{{ tip.title }}</span>
          <span class="tip-desc">{{ tip.desc }}</span>
        </li>
      </ul>
    </a-card>
  </section>
</template>

<style scoped>
  .insights {
    display: grid;
    grid-template-columns: 220px minmax(0, 1.15fr) minmax(0, 1fr);
    align-items: stretch;
    gap: 16px;
  }

  .panel {
    height: 100%;
    border: 1px solid #f0f0f0;
    border-radius: 10px;
  }

  .quota-panel {
    background: linear-gradient(180deg, #f7f9fc 0%, #ffffff 100%);
  }

  .panel-title {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 14px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
  }

  .panel-icon {
    color: rgba(0, 0, 0, 0.75);
  }

  .quota-value {
    display: flex;
    align-items: baseline;
    gap: 4px;
    margin-top: 14px;
  }

  .quota-number {
    font-size: 32px;
    font-weight: 600;
    line-height: 1;
    color: #fa8c16;
  }

  .quota-unit {
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }

  .quota-label {
    margin-left: auto;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .quota-bar {
    margin-top: 12px;
    height: 6px;
    border-radius: 3px;
    background: #f0f0f0;
    overflow: hidden;
  }

  .quota-bar-inner {
    height: 100%;
    border-radius: 3px;
    background: #52c41a;
    transition: width 0.3s;
  }

  .topic-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 12px;
  }

  .topic-chip {
    padding: 5px 12px;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.75);
    background: #fafafa;
    border: 1px solid #f0f0f0;
    border-radius: 8px;
    cursor: pointer;
    transition: all 0.2s;
  }

  .topic-chip:hover {
    color: #1677ff;
    border-color: #91caff;
    background: #e6f4ff;
  }

  .tip-list {
    display: flex;
    flex-direction: column;
    gap: 16px;
    margin: 14px 0 0;
    padding: 0;
    list-style: none;
  }

  .tip-item {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 13px;
    line-height: 1.4;
  }

  .tip-index {
    flex: none;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 20px;
    height: 20px;
    font-size: 12px;
    font-weight: 600;
    color: #fff;
    background: #52c41a;
    border-radius: 50%;
  }

  .tip-title {
    flex: none;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
  }

  .tip-desc {
    min-width: 0;
    overflow: hidden;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  @media (max-width: 992px) {
    .insights {
      grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    }

    .topics-panel {
      grid-column: span 2;
      order: -1;
    }
  }

  @media (max-width: 640px) {
    .insights {
      grid-template-columns: minmax(0, 1fr);
    }

    .topics-panel {
      grid-column: auto;
    }
  }
</style>
