<script setup lang="ts">
  // 与 BasicLayout 中 keep-alive 的 include 对应，确保列表页被缓存
  defineOptions({ name: 'PassageListPage' })

  import { onActivated, reactive, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import { Modal, message } from 'ant-design-vue'
  import dayjs from 'dayjs'
  import { ARTICLE_STATUS_OPTIONS, articleStatusMeta } from '@/constants/article'
  import {
    deleteArticle,
    getArticleFull,
    getArticlePdfUrl,
    listArticleByPage,
  } from '@/service/article'
  import { sanitizeFileName } from '@/utils/file'
  import type { ArticleFullVO, ArticleVO } from '@/types/article'

  const router = useRouter()

  const loading = ref(false)
  const list = ref<ArticleVO[]>([])
  const status = ref<string | undefined>(undefined)
  const searchKey = ref('')

  const pagination = reactive({
    current: 1,
    pageSize: 10,
    total: 0,
  })

  const columns = [
    { title: '标题', dataIndex: 'mainTitle', key: 'title', ellipsis: true },
    { title: '选题', dataIndex: 'topic', key: 'topic', ellipsis: true, width: 200 },
    { title: '状态', dataIndex: 'status', key: 'status', width: 110 },
    { title: '创建时间', dataIndex: 'createTime', key: 'createTime', width: 170 },
    { title: '操作', key: 'action', width: 240 },
  ]

  async function fetchList() {
    loading.value = true
    try {
      const page = await listArticleByPage({
        pageNum: pagination.current,
        pageSize: pagination.pageSize,
        status: status.value,
        searchKey: searchKey.value.trim() || undefined,
      })
      list.value = page.records ?? []
      pagination.total = page.totalRow ?? 0
    } catch (error) {
      message.error(error instanceof Error ? error.message : '文章列表加载失败')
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

  // 点击输入框的清除按钮时不触发 search，需要在这里补一次查询
  function handleKeywordChange(event: Event) {
    const value = (event.target as HTMLInputElement).value
    if (!value.trim()) {
      searchKey.value = ''
      handleSearch()
    }
  }

  function handleTableChange(info: { current?: number; pageSize?: number }) {
    pagination.current = info.current ?? 1
    pagination.pageSize = info.pageSize ?? 10
    fetchList()
  }

  /**
   * 导出 PDF：交给浏览器原生下载。
   *
   * 后端是流式输出（先下发响应头再边渲染边写），所以点击后浏览器的
   * 「下载」气泡会立刻出现并显示进度，前端不弹 loading、不占住页面。
   */
  function handleExport(record: ArticleVO) {
    if (record.status !== 'COMPLETED') {
      message.warning('文章生成完成后才能导出')
      return
    }
    const name = sanitizeFileName(record.mainTitle || record.topic || '未命名文章')
    const link = document.createElement('a')
    link.href = getArticlePdfUrl(record.taskId)
    // 跨域时 download 属性会被忽略，真实文件名由后端 Content-Disposition 决定
    link.download = `${name}.pdf`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
  }

  /** 拼出导出的 Markdown：标题 + 副标题 + 带配图的正文 */
  function buildMarkdown(article: ArticleFullVO): string {
    const title = article.mainTitle?.trim() ?? ''
    const body = article.fullContent ?? ''
    // 模型有时会在正文开头再输出一次 "# 主标题"，导出时统一用标题字段
    const withoutTitle = title ? body.replace(/^#\s+.*$/m, '') : body

    const blocks: string[] = []
    if (title) {
      blocks.push(`# ${title}`)
    }
    if (article.subTitle) {
      blocks.push(`> ${article.subTitle}`)
    }
    blocks.push(withoutTitle.trim())
    return `${blocks.filter(Boolean).join('\n\n')}\n`
  }

  /** 导出 Markdown：拿 fullContent 在前端拼成 .md，再交给浏览器下载 */
  async function handleExportMarkdown(record: ArticleVO) {
    if (record.status !== 'COMPLETED') {
      message.warning('文章生成完成后才能导出')
      return
    }
    try {
      const article = await getArticleFull(record.taskId)
      const name = sanitizeFileName(
        article.mainTitle || record.mainTitle || record.topic || '未命名文章',
      )
      const blob = new Blob([buildMarkdown(article)], {
        type: 'text/markdown;charset=utf-8',
      })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `${name}.md`
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      // 立即 revoke 在部分浏览器会中断下载，放到下一个事件循环
      setTimeout(() => URL.revokeObjectURL(url), 0)
    } catch (error) {
      message.error(error instanceof Error ? error.message : '导出 Markdown 失败')
    }
  }

  function openDetail(record: ArticleVO) {
    router.push(`/passage/detail/${record.taskId}`)
  }

  function handleDelete(record: ArticleVO) {
    Modal.confirm({
      title: '确认删除这篇文章？',
      content: `「${record.mainTitle || record.topic}」删除后不可恢复`,
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await deleteArticle(record.id)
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

  // 页面被 keep-alive 缓存，每次重新进入都刷新一次
  onActivated(fetchList)
</script>

<template>
  <div class="page">
    <a-card :bordered="false">
      <template #title>
        <div class="card-title">
          <span>我的文章</span>
          <a-button type="primary" size="small" @click="router.push('/passage/edit')">
            新建文章
          </a-button>
        </div>
      </template>

      <div class="toolbar">
        <a-input-search
          v-model:value="searchKey"
          placeholder="搜索选题或标题"
          allow-clear
          style="width: 260px"
          @search="handleSearch"
          @change="handleKeywordChange"
        />
        <a-select
          v-model:value="status"
          :options="ARTICLE_STATUS_OPTIONS"
          placeholder="全部状态"
          allow-clear
          style="width: 160px"
          @change="handleSearch"
        />
        <a-button @click="handleSearch">刷新</a-button>
      </div>

      <a-table
        :columns="columns"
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
            <a @click="openDetail(record)">{{ record.mainTitle || record.topic || '未命名文章' }}</a>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-tag :color="articleStatusMeta(record.status).color">
              {{ articleStatusMeta(record.status).text }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'createTime'">
            <span v-if="record.createTime">
              {{ dayjs(record.createTime).format('YYYY-MM-DD HH:mm') }}
            </span>
            <span v-else>-</span>
          </template>
          <template v-else-if="column.key === 'action'">
            <a-space>
              <!-- 人工确认流程进行中的任务：直接回到对应步骤继续改稿 -->
              <a-button
                v-if="['PENDING', 'PROCESSING', 'WAITING'].includes(record.status)"
                type="link"
                size="small"
                @click="router.push({ path: '/passage/edit', query: { taskId: record.taskId } })"
              >
                继续创作
              </a-button>
              <a-button type="link" size="small" @click="openDetail(record)">查看</a-button>
              <!-- 点击即交给浏览器下载 PDF，前端不等待、不阻塞 -->
              <a-button
                type="link"
                size="small"
                :disabled="record.status !== 'COMPLETED'"
                :title="record.status === 'COMPLETED' ? '导出 PDF' : '生成完成后才能导出'"
                @click="handleExport(record)"
              >
                导出
              </a-button>
              <a-button
                type="link"
                size="small"
                :disabled="record.status !== 'COMPLETED'"
                :title="record.status === 'COMPLETED' ? '导出 Markdown（.md）' : '生成完成后才能导出'"
                @click="handleExportMarkdown(record)"
              >
                MD
              </a-button>
              <a-button type="link" size="small" danger @click="handleDelete(record)">
                删除
              </a-button>
            </a-space>
          </template>
        </template>
        <template #emptyText>
          <a-empty :description="searchKey.trim() ? '没有匹配的文章' : '还没有生成过文章'">
            <a-button
              v-if="!searchKey.trim()"
              type="primary"
              @click="router.push('/passage/edit')"
            >
              去创作
            </a-button>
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
</style>
