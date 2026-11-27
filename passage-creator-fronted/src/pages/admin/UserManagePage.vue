<script setup lang="ts">
  import { onMounted, reactive, ref } from 'vue'
  import { Modal, message } from 'ant-design-vue'
  import dayjs from 'dayjs'
  import { createUser, deleteUser, listUserVoByPage, updateUser } from '@/service/user'
  import { useUserStore } from '@/stores/user'
  import { USER_ROLE_ADMIN, USER_ROLE_USER, USER_ROLE_VIP } from '@/constants/user'
  import type { UserId, UserItem } from '@/types/user'

  const userStore = useUserStore()

  const loading = ref(false)
  const users = ref<UserItem[]>([])

  const pagination = reactive({
    current: 1,
    pageSize: 10,
    total: 0,
  })

  /** 排序：后端按 sortField / sortOrder 排序，这两个字段始终要传 */
  const sort = reactive({
    field: 'createTime',
    order: 'descend',
  })

  /** 查询条件：与后端 UserQueryRequest 对应 */
  const query = reactive({
    userAccount: '',
    userName: '',
    userRole: undefined as string | undefined,
  })

  /**
   * 已生效的查询条件
   * 输入框里的条件要点了「查询」才生效，刷新是按这份条件重新拉取，
   * 这样「刷新」和「查询」的语义才是分开的
   */
  const appliedQuery = reactive({
    userAccount: '',
    userName: '',
    userRole: undefined as string | undefined,
  })

  const roleOptions = [
    { label: '管理员', value: USER_ROLE_ADMIN },
    { label: '永久会员', value: USER_ROLE_VIP },
    { label: '普通用户', value: USER_ROLE_USER },
  ]

  async function fetchUsers() {
    loading.value = true
    try {
      const res = await listUserVoByPage({
        pageNum: pagination.current,
        pageSize: pagination.pageSize,
        sortField: sort.field,
        sortOrder: sort.order,
        userAccount: appliedQuery.userAccount || undefined,
        userName: appliedQuery.userName || undefined,
        userRole: appliedQuery.userRole || undefined,
      })
      const body = res.data
      if (body.code !== 0 || !body.data) {
        message.error(body.message || '用户列表加载失败')
        users.value = []
        pagination.total = 0
        return
      }
      users.value = body.data.records ?? []
      pagination.total = body.data.totalRow ?? 0
    } catch (error) {
      message.error(error instanceof Error ? error.message : '用户列表加载失败')
      users.value = []
      pagination.total = 0
    } finally {
      loading.value = false
    }
  }

  /** 查询：把输入的条件生效，并回到第一页 */
  function handleSearch() {
    // allow-clear 清空后值是 undefined，这里统一成空字符串
    appliedQuery.userAccount = query.userAccount?.trim() ?? ''
    appliedQuery.userName = query.userName?.trim() ?? ''
    appliedQuery.userRole = query.userRole
    pagination.current = 1
    fetchUsers()
  }

  /** 刷新：按已生效的条件重新拉取当前页 */
  function handleRefresh() {
    fetchUsers()
  }

  function handleReset() {
    query.userAccount = ''
    query.userName = ''
    query.userRole = undefined
    handleSearch()
  }

  function handleTableChange(
    paginationInfo: { current?: number; pageSize?: number },
    _filters?: unknown,
    sorter?: { field?: string | string[]; order?: string | null },
  ) {
    pagination.current = paginationInfo.current ?? 1
    pagination.pageSize = paginationInfo.pageSize ?? 10
    if (sorter?.order) {
      const field = Array.isArray(sorter.field) ? sorter.field[0] : sorter.field
      if (field) {
        sort.field = field
      }
      sort.order = sorter.order
    }
    fetchUsers()
  }

  /** ---------- 新增用户 ---------- */
  const createOpen = ref(false)
  const createLoading = ref(false)
  const createForm = reactive({
    userAccount: '',
    userName: '',
    userAvatar: '',
    userProfile: '',
    userRole: USER_ROLE_USER,
  })

  function openCreate() {
    createForm.userAccount = ''
    createForm.userName = ''
    createForm.userAvatar = ''
    createForm.userProfile = ''
    createForm.userRole = USER_ROLE_USER
    createOpen.value = true
  }

  async function handleCreate() {
    const account = createForm.userAccount.trim()
    if (!account) {
      message.warning('请输入账号')
      return
    }
    createLoading.value = true
    try {
      const res = await createUser({
        userAccount: account,
        userName: createForm.userName.trim() || undefined,
        userAvatar: createForm.userAvatar.trim() || undefined,
        userProfile: createForm.userProfile.trim() || undefined,
        userRole: createForm.userRole,
      })
      const body = res.data
      if (body.code !== 0) {
        message.error(body.message || '创建用户失败')
        return
      }
      message.success(`用户「${account}」创建成功，初始密码 12345678`)
      createOpen.value = false
      pagination.current = 1
      fetchUsers()
    } catch (error) {
      message.error(error instanceof Error ? error.message : '创建用户失败，请稍后重试')
    } finally {
      createLoading.value = false
    }
  }

  /** ---------- 编辑用户 ---------- */
  const editOpen = ref(false)
  const editLoading = ref(false)
  const editForm = reactive({
    id: undefined as UserId | undefined,
    userName: '',
    userAvatar: '',
    userProfile: '',
    userRole: USER_ROLE_USER,
  })

  function openEdit(record: UserItem) {
    editForm.id = record.id
    editForm.userName = record.userName ?? ''
    editForm.userAvatar = record.userAvatar ?? ''
    editForm.userProfile = record.userProfile ?? ''
    editForm.userRole = record.userRole || USER_ROLE_USER
    editOpen.value = true
  }

  async function handleEdit() {
    if (!editForm.id) {
      message.warning('缺少用户 id')
      return
    }
    editLoading.value = true
    try {
      const res = await updateUser({
        id: editForm.id,
        userName: editForm.userName.trim(),
        userAvatar: editForm.userAvatar.trim(),
        userProfile: editForm.userProfile.trim(),
        userRole: editForm.userRole,
      })
      const body = res.data
      if (body.code !== 0) {
        message.error(body.message || '更新用户失败')
        return
      }
      if (body.data === false) {
        message.error('更新失败：用户不存在或信息未发生变化')
        return
      }
      message.success('更新成功')
      editOpen.value = false
      // 改的可能是自己，刷新一下本地登录信息
      if (editForm.id === userStore.loginUser?.id) {
        userStore.refreshLoginUser()
      }
      fetchUsers()
    } catch (error) {
      message.error(error instanceof Error ? error.message : '更新用户失败，请稍后重试')
    } finally {
      editLoading.value = false
    }
  }

  /** ---------- 删除用户 ---------- */
  function handleDelete(record: UserItem) {
    if (record.id && record.id === userStore.loginUser?.id) {
      message.warning('不能删除当前登录的账号')
      return
    }
    Modal.confirm({
      title: '确认删除该用户？',
      content: `「${record.userAccount}」删除后不可恢复`,
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          const res = await deleteUser({ id: record.id })
          const body = res.data
          if (body.code !== 0) {
            message.error(body.message || '删除用户失败')
            return
          }
          if (body.data === false) {
            // 后端删除失败时返回 code 0 + data false，这里不能当成成功
            message.error('删除失败：用户不存在或已被删除')
            return
          }
          message.success('删除成功')
          // 当前页被删空时回到上一页
          if (users.value.length === 1 && pagination.current > 1) {
            pagination.current -= 1
          }
          fetchUsers()
        } catch (error) {
          message.error(error instanceof Error ? error.message : '删除用户失败，请稍后重试')
        }
      },
    })
  }

  /** 角色标签文案 */
  function roleLabel(role?: string) {
    if (role === USER_ROLE_ADMIN) {
      return '管理员'
    }
    if (role === USER_ROLE_VIP) {
      return '永久会员'
    }
    return '普通用户'
  }

  /** 角色标签颜色：管理员红色、会员金色、普通用户蓝色 */
  function roleColor(role?: string) {
    if (role === USER_ROLE_ADMIN) {
      return '#cf1322'
    }
    if (role === USER_ROLE_VIP) {
      return '#fa8c16'
    }
    return '#1677ff'
  }

  onMounted(fetchUsers)
</script>

<template>
  <div class="page">
    <a-card :bordered="false">
      <template #title>
        <div class="card-title">
          <span>用户管理</span>
          <a-space>
            <a-button type="primary" size="small" @click="openCreate">新增用户</a-button>
            <a-button size="small" :loading="loading" @click="handleRefresh">刷新</a-button>
          </a-space>
        </div>
      </template>

      <a-form :model="query" layout="inline" class="filter-bar" @finish="handleSearch">
        <a-form-item label="账号" name="userAccount">
          <a-input
            v-model:value="query.userAccount"
            placeholder="按账号搜索"
            allow-clear
            style="width: 180px"
          />
        </a-form-item>
        <a-form-item label="昵称" name="userName">
          <a-input
            v-model:value="query.userName"
            placeholder="按昵称搜索"
            allow-clear
            style="width: 180px"
          />
        </a-form-item>
        <a-form-item label="角色" name="userRole">
          <a-select
            v-model:value="query.userRole"
            placeholder="全部"
            allow-clear
            style="width: 140px"
            :options="roleOptions"
          />
        </a-form-item>
        <a-form-item>
          <a-space>
            <a-button type="primary" html-type="submit">查询</a-button>
            <a-button @click="handleReset">重置</a-button>
          </a-space>
        </a-form-item>
      </a-form>

      <a-table
        :columns="[
          { title: 'ID', dataIndex: 'id', key: 'id', width: 90 },
          { title: '账号', dataIndex: 'userAccount', key: 'userAccount' },
          { title: '昵称', dataIndex: 'userName', key: 'userName' },
          {
            title: '角色',
            dataIndex: 'userRole',
            key: 'userRole',
            width: 100,
          },
          {
            title: '简介',
            dataIndex: 'userProfile',
            key: 'userProfile',
            ellipsis: true,
          },
          {
            title: '创建时间',
            dataIndex: 'createTime',
            key: 'createTime',
            width: 200,
            sorter: true,
            customRender: ({ text }: { text?: string }) =>
              text ? dayjs(text).format('YYYY-MM-DD HH:mm:ss') : '-',
          },
          { title: '操作', key: 'action', width: 140 },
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
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'userRole'">
            <span :style="{ color: roleColor(record.userRole), fontWeight: 500 }">
              {{ roleLabel(record.userRole) }}
            </span>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <a-button type="link" size="small" @click="openEdit(record)">编辑</a-button>
              <a-button type="link" size="small" danger @click="handleDelete(record)">删除</a-button>
            </a-space>
          </template>
        </template>
      </a-table>
    </a-card>

    <!-- 新增用户 -->
    <a-modal
      v-model:open="createOpen"
      title="新增用户"
      :confirm-loading="createLoading"
      ok-text="创建"
      cancel-text="取消"
      @ok="handleCreate"
    >
      <a-form layout="vertical">
        <a-form-item label="账号" required>
          <a-input v-model:value="createForm.userAccount" placeholder="登录账号，全局唯一" />
        </a-form-item>
        <a-form-item label="昵称">
          <a-input v-model:value="createForm.userName" placeholder="用户昵称" />
        </a-form-item>
        <a-form-item label="头像地址">
          <a-input v-model:value="createForm.userAvatar" placeholder="头像图片 URL" />
        </a-form-item>
        <a-form-item label="简介">
          <a-textarea v-model:value="createForm.userProfile" placeholder="一句话介绍" :rows="3" />
        </a-form-item>
        <a-form-item label="角色">
          <a-radio-group v-model:value="createForm.userRole" :options="roleOptions" />
        </a-form-item>
        <a-alert type="info" show-icon message="新用户初始密码为 12345678，请提醒用户尽快修改。" />
      </a-form>
    </a-modal>

    <!-- 编辑用户 -->
    <a-modal
      v-model:open="editOpen"
      title="编辑用户"
      :confirm-loading="editLoading"
      ok-text="保存"
      cancel-text="取消"
      @ok="handleEdit"
    >
      <a-form layout="vertical">
        <a-form-item label="昵称">
          <a-input v-model:value="editForm.userName" placeholder="用户昵称" />
        </a-form-item>
        <a-form-item label="头像地址">
          <a-input v-model:value="editForm.userAvatar" placeholder="头像图片 URL" />
        </a-form-item>
        <a-form-item label="简介">
          <a-textarea v-model:value="editForm.userProfile" placeholder="一句话介绍" :rows="3" />
        </a-form-item>
        <a-form-item label="角色">
          <a-radio-group v-model:value="editForm.userRole" :options="roleOptions" />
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

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .filter-bar {
    margin-bottom: 16px;
    padding-bottom: 16px;
    border-bottom: 1px solid #f0f0f0;
  }
</style>
