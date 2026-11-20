<script setup lang="ts">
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
</script>

<template>
  <section class="insights">
    <a-card :bordered="false" class="panel quota-panel">
      <div class="panel-title">
        <CrownOutlined class="panel-icon" />
        <span>创作配额</span>
      </div>
      <div class="quota-row">
        <span class="quota-badge">剩余 {{ props.quotaRemaining }} 次</span>
        <span class="quota-total">共 {{ props.quotaTotal }} 次</span>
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
          <span class="tip-body">
            <span class="tip-title">{{ tip.title }}</span>
            <span class="tip-desc">{{ tip.desc }}</span>
          </span>
        </li>
      </ul>
    </a-card>
  </section>
</template>

<style scoped>
  .insights {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }

  .panel {
    border: 1px solid #f0f0f0;
    border-radius: 12px;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.03);
  }

  .panel :deep(.ant-card-body) {
    padding: 16px;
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
    color: rgba(0, 0, 0, 0.7);
  }

  .quota-row {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-top: 14px;
  }

  .quota-badge {
    padding: 4px 12px;
    font-size: 12px;
    font-weight: 600;
    color: #ad6800;
    background: #fffbe6;
    border-radius: 14px;
  }

  .quota-total {
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .topic-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
    margin-top: 12px;
  }

  .topic-chip {
    display: block;
    width: 100%;
    padding: 8px 12px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.7);
    text-align: left;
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
    align-items: flex-start;
    gap: 10px;
  }

  .tip-index {
    flex: none;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 22px;
    height: 22px;
    margin-top: 1px;
    font-size: 12px;
    font-weight: 600;
    color: #fff;
    background: #52c41a;
    border-radius: 50%;
  }

  .tip-body {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }

  .tip-title {
    font-size: 13px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.85);
  }

  .tip-desc {
    font-size: 11px;
    line-height: 1.5;
    color: rgba(0, 0, 0, 0.45);
  }
</style>
