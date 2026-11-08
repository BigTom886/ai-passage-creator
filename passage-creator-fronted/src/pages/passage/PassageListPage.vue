<script setup lang="ts">
  import { onMounted, reactive, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import { Modal, message } from 'ant-design-vue'
  import dayjs from 'dayjs'
  import { deletePassage, getPassageList } from '@/service/passage'
  import type { PassageInfo } from '@/types/passage'

  const router = useRouter()

  const loading = ref(false)
  const list = ref<PassageInfo[]>([])
  const keyword = ref('')

  const pagination = reactive({
    current: 1,
    pageSize: 10,
    total: 0,
  })

  async function fetchList() {
    loading.value = true
    try {
      const page = await getPassageList({
        pageNum: pagination.current,
        pageSize: pagination.pageSize,
        keyword: keyword.value || undefined,
      })
      list.value = page?.list ?? []
      pagination.total = page?.total ?? 0
    } catch (error) {
      message.error(error instanceof Error ? error.message : '段落列表加载失败')
      list.value = []
      pagination.total = 0
    } finally {
      loading.value = false
    }
  }

  function handleSearch() {
    pagination.current = 1
    fetchList()
  }

  function handleTableChange(paginationInfo: { current?: number; pageSize?: number }) {
    pagination.current = paginationInfo.current ?? 1
    pagination.pageSize = paginationInfo.pageSize ?? 10
    fetchList()
  }

  function handleEdit(record: PassageInfo) {
    router.push(`/passage/edit/${record.id}`)
  }

  function handleDelete(record: PassageInfo) {
    Modal.confirm({
      title: '确认删除该段落？',
      content: `「${record.title}」删除后不可恢复`,
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await deletePassage([record.id])
          message.success('删除成功')
          if (list.value.length === 1 && pagination.current > 1) {
            pagination.current -= 1
          }
          fetchList()
        } catch (error) {
          message.error(error instanceof Error ? error.message : '删除失败')
        }
      },
    })
  }

  onMounted(fetchList)
</script>

<template>
  <div class="page">
    <a-card :bordered="false">
      <template #title>
        <div class="card-title">
          <span>我的创作</span>
          <a-button type="primary" size="small" @click="router.push('/passage/edit')">
            新建段落
          </a-button>
        </div>
      </template>

      <div class="toolbar">
        <a-input-search
          v-model:value="keyword"
          placeholder="按标题或正文搜索"
          allow-clear
          style="width: 260px"
          @search="handleSearch"
        />
        <a-button @click="handleSearch">查询</a-button>
      </div>

      <a-table
        :columns="[
          { title: '标题', dataIndex: 'title', key: 'title', ellipsis: true },
          {
            title: '内容摘要',
            dataIndex: 'content',
            key: 'content',
            ellipsis: true,
          },
          { title: '模型', dataIndex: 'model', key: 'model', width: 140 },
          {
            title: '更新时间',
            dataIndex: 'updateTime',
            key: 'updateTime',
            width: 190,
            customRender: ({ text }: { text?: string }) =>
              text ? dayjs(text).format('YYYY-MM-DD HH:mm') : '-',
          },
        ]"
        :data-source="list"
        :loading="loading"
        row-key="id"
        :pagination="{
          current: pagination.current,
          pageSize: pagination.pageSize,
          total: pagination.total,
          showSizeChanger: true,
          showTotal: (total: number) => `共 ${total} 条`,
        }"
        @change="handleTableChange"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'title'">
            <a @click="handleEdit(record)">{{ record.title }}</a>
          </template>
          <template v-else-if="column.key === 'content'">
            <span class="content-preview">{{ record.content }}</span>
          </template>
          <template v-else-if="column.key === 'model'">
            <a-tag v-if="record.model" color="blue">{{ record.model }}</a-tag>
            <span v-else>-</span>
          </template>
          <template v-else-if="column.key === 'updateTime'">
            <span v-if="record.updateTime">{{ dayjs(record.updateTime).format('YYYY-MM-DD HH:mm') }}</span>
            <span v-else>-</span>
          </template>
        </template>
        <template #emptyText>
          <a-empty description="还没有创作记录">
            <a-button type="primary" @click="router.push('/passage/edit')">去创作</a-button>
          </a-empty>
        </template>
      </a-table>
    </a-card>
  </div>
</template>

<style scoped>
  .page {
    max-width: 1080px;
    margin: 0 auto;
  }

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .toolbar {
    display: flex;
    gap: 8px;
    margin-bottom: 16px;
  }

  .content-preview {
    color: rgba(0, 0, 0, 0.55);
  }
</style>
