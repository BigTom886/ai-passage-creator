<script setup lang="ts">
  import { onMounted, reactive, ref } from 'vue'
  import { message } from 'ant-design-vue'
  import dayjs from 'dayjs'
  import { getUserList } from '@/service/user'
  import type { UserInfo } from '@/types/user'

  const loading = ref(false)
  const users = ref<UserInfo[]>([])

  const pagination = reactive({
    current: 1,
    pageSize: 10,
    total: 0,
  })

  async function fetchUsers() {
    loading.value = true
    try {
      const page = await getUserList({
        pageNum: pagination.current,
        pageSize: pagination.pageSize,
      })
      users.value = page?.list ?? []
      pagination.total = page?.total ?? 0
    } catch (error) {
      message.error(error instanceof Error ? error.message : '用户列表加载失败')
      users.value = []
      pagination.total = 0
    } finally {
      loading.value = false
    }
  }

  function handleTableChange(paginationInfo: { current?: number; pageSize?: number }) {
    pagination.current = paginationInfo.current ?? 1
    pagination.pageSize = paginationInfo.pageSize ?? 10
    fetchUsers()
  }

  onMounted(fetchUsers)
</script>

<template>
  <div class="page">
    <a-card :bordered="false">
      <template #title>
        <div class="card-title">
          <span>用户管理</span>
          <a-button type="primary" size="small" :loading="loading" @click="fetchUsers">刷新</a-button>
        </div>
      </template>

      <a-table
        :columns="[
          { title: 'ID', dataIndex: 'id', key: 'id', width: 80 },
          { title: '账号', dataIndex: 'userAccount', key: 'userAccount' },
          { title: '昵称', dataIndex: 'userName', key: 'userName' },
          {
            title: '创建时间',
            dataIndex: 'createTime',
            key: 'createTime',
            width: 200,
            customRender: ({ text }: { text?: string }) =>
              text ? dayjs(text).format('YYYY-MM-DD HH:mm:ss') : '-',
          },
        ]"
        :data-source="users"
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
        <template #emptyText>
          <a-empty description="暂无用户数据" />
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
</style>
