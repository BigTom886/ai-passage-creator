<script setup lang="ts">
  import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import { CrownOutlined } from '@ant-design/icons-vue'
  import MarkdownBody from '@/components/MarkdownBody.vue'
  import TopicInsights from '@/components/TopicInsights.vue'
  import { useArticleStream } from '@/composables/useArticleStream'
  import {
    ARTICLE_STYLE_TEXT,
    FREE_DAILY_ARTICLE_LIMIT,
    IMAGE_METHOD_OPTIONS,
  } from '@/constants/article'
  import {
    confirmContent,
    confirmOutline,
    confirmTitle,
    generateArticle,
    getArticleByTaskId,
    getArticleQuota,
    listArticleStyles,
  } from '@/service/article'
  import { useUserStore } from '@/stores/user'
  import type { ArticleQuota, ArticleStyleOption, ArticleVO } from '@/types/article'

  const route = useRoute()
  const router = useRouter()

  /** 任务 ID：从生成的返回里拿，或从 query 里恢复（刷新 / 继续创作） */
  const taskId = ref(String(route.query.taskId ?? ''))
  const topic = ref('')
  const style = ref('')
  const imageSources = ref<string[]>([])
  const styleOptions = ref<ArticleStyleOption[]>([])
  const submitting = ref(false)

  const userStore = useUserStore()

  /** 今日配额，null 表示尚未加载完成 */
  const quota = ref<ArticleQuota | null>(null)
  const quotaLoading = ref(false)

  /** 会员 / 管理员不限次数；配额接口返回前先用本地登录信息兜底 */
  const unlimited = computed(() => quota.value?.unlimited ?? (userStore.isVip || userStore.isAdmin))
  const quotaTotal = computed(() => quota.value?.limit ?? FREE_DAILY_ARTICLE_LIMIT)
  const quotaRemaining = computed(() => quota.value?.remaining ?? FREE_DAILY_ARTICLE_LIMIT)
  const quotaExhausted = computed(() => !unlimited.value && quotaRemaining.value <= 0)

  /** 配图方式：非会员锁定表情包与 SVG */
  const imageMethodOptions = computed(() =>
    IMAGE_METHOD_OPTIONS.map((item) => {
      const locked = item.vipOnly && !unlimited.value
      return {
        ...item,
        locked,
        disabled: item.disabled || locked,
        title: locked
          ? '会员专享配图方式，升级会员后可用'
          : item.disabled
            ? '该配图方式暂未开放'
            : '',
      }
    }),
  )

  /** 会员状态变化（如支付后刷新）时，清掉已失效的会员专享选择 */
  watch(unlimited, (canUseAll) => {
    if (canUseAll) {
      return
    }
    imageSources.value = imageSources.value.filter((value) => {
      const option = IMAGE_METHOD_OPTIONS.find((item) => item.value === value)
      return !option?.vipOnly
    })
  })

  async function fetchQuota() {
    quotaLoading.value = true
    try {
      quota.value = await getArticleQuota()
    } catch {
      // 配额接口异常时保留兜底值，不阻塞创作
    } finally {
      quotaLoading.value = false
    }
  }

  const stream = useArticleStream()
  const {
    running,
    stage,
    phase,
    mainTitle,
    subTitle,
    outline,
    outlineRaw,
    content,
    images,
    coverImage,
    errorMessage,
  } = stream

  /**
   * 人工编辑中的草稿，与「服务端流式结果」严格分开：
   * 流式回调只改 mainTitle/outline/content，绝不会覆盖用户正在输入的草稿。
   */
  const titleDraft = reactive({ mainTitle: '', subTitle: '' })
  const outlineDraft = ref<Array<{ title: string; points: string[] }>>([])
  const contentDraft = ref('')

  /** 实时输出容器：内容追加时自动滚到底，始终能看到最新输出 */
  const contentBox = ref<HTMLElement | null>(null)

  watch([outlineRaw, content], async () => {
    await nextTick()
    const box = contentBox.value
    if (box) {
      box.scrollTop = box.scrollHeight
    }
  })

  const STEP_ITEMS = [{ title: '标题' }, { title: '大纲' }, { title: '正文' }, { title: '配图' }]

  const PHASE_STEP: Record<string, number> = {
    CREATED: 0,
    TITLE_GENERATING: 0,
    WAIT_TITLE: 0,
    OUTLINE_GENERATING: 1,
    WAIT_OUTLINE: 1,
    CONTENT_GENERATING: 2,
    WAIT_CONTENT: 2,
    IMAGE_GENERATING: 3,
    COMPLETED: 4,
    FAILED: 0,
  }

  const currentStep = computed(() => Math.min(PHASE_STEP[phase.value] ?? 0, 3))

  /** 当前界面，完全由 phase 决定（刷新后也能落到正确的一步） */
  const view = computed(() => {
    if (!taskId.value) {
      return 'topic'
    }
    switch (phase.value) {
      case 'CREATED':
      case 'TITLE_GENERATING':
        return 'title-loading'
      case 'WAIT_TITLE':
        return 'title-edit'
      case 'OUTLINE_GENERATING':
        return 'outline-loading'
      case 'WAIT_OUTLINE':
        return 'outline-edit'
      case 'CONTENT_GENERATING':
        return 'content-loading'
      case 'WAIT_CONTENT':
        return 'content-edit'
      case 'IMAGE_GENERATING':
        return 'image'
      case 'COMPLETED':
        return 'done'
      case 'FAILED':
        return 'failed'
      default:
        return 'topic'
    }
  })

  const busy = computed(
    () =>
      running.value ||
      ['TITLE_GENERATING', 'OUTLINE_GENERATING', 'CONTENT_GENERATING', 'IMAGE_GENERATING'].includes(
        phase.value,
      ),
  )

  /** 左侧流程：与 phase 一一对应，用于高亮当前进度 */
  const FLOW_STEPS = [
    { title: '生成标题', desc: 'AI 分析选题给出标题', phases: ['CREATED', 'TITLE_GENERATING'] },
    { title: '确认标题', desc: '可修改，确认后继续', phases: ['WAIT_TITLE'] },
    { title: '生成大纲', desc: '按确认后的标题规划结构', phases: ['OUTLINE_GENERATING'] },
    { title: '确认大纲', desc: '可增删章节与要点', phases: ['WAIT_OUTLINE'] },
    { title: '生成正文', desc: '按大纲流式撰写全文', phases: ['CONTENT_GENERATING'] },
    { title: '确认正文', desc: '可编辑 Markdown 原文', phases: ['WAIT_CONTENT'] },
    { title: '生成配图', desc: '分析需求并检索 / 绘制配图', phases: ['IMAGE_GENERATING', 'COMPLETED'] },
  ]

  const activeFlowIndex = computed(() => {
    const index = FLOW_STEPS.findIndex((step) => step.phases.includes(phase.value))
    return index === -1 ? 0 : index
  })

  const chatStyleChips = computed(() => [
    { value: '', text: '默认' },
    ...(styleOptions.value.length
      ? styleOptions.value
      : Object.entries(ARTICLE_STYLE_TEXT).map(([value, text]) => ({ value, text }))),
  ])

  const handlers = {
    onStageDone: (next: string) => syncDraft(next),
    onFinished: () => {
      void refreshArticle()
    },
  }

  /** 阶段结束：把服务端产物灌进草稿，交给用户改 */
  function syncDraft(next: string) {
    if (next === 'WAIT_TITLE') {
      titleDraft.mainTitle = mainTitle.value
      titleDraft.subTitle = subTitle.value
    } else if (next === 'WAIT_OUTLINE') {
      outlineDraft.value = outline.value.map((item) => ({
        title: item.title,
        points: [...item.points],
      }))
    } else if (next === 'WAIT_CONTENT') {
      contentDraft.value = content.value
    }
  }

  function applyArticle(article: ArticleVO) {
    topic.value = article.topic
    style.value = article.style ?? ''
    phase.value = article.phase ?? fallbackPhase(article)
    titleDraft.mainTitle = article.mainTitle ?? ''
    titleDraft.subTitle = article.subTitle ?? ''
    outlineDraft.value = (article.outline ?? []).map((item) => ({
      title: item.title,
      points: [...(item.points ?? [])],
    }))
    contentDraft.value = article.content ?? ''
  }

  /** 老数据没有 phase 时按 status 兜底 */
  function fallbackPhase(article: ArticleVO) {
    if (article.status === 'COMPLETED') return 'COMPLETED'
    if (article.status === 'FAILED') return 'FAILED'
    return 'CREATED'
  }

  async function refreshArticle(): Promise<ArticleVO | null> {
    try {
      const article = await getArticleByTaskId(taskId.value)
      if (article) {
        applyArticle(article)
      }
      return article
    } catch {
      // 查询失败时保留流式结果，不阻塞用户
      return null
    }
  }

  /**
   * 顺序不能反：先订阅再 POST。
   * 否则后端可能在前端连上 SSE 之前就已经推完第一批 token。
   */
  async function subscribeThen(action: () => Promise<unknown>) {
    await stream.start(taskId.value, handlers)
    await action()
  }

  // ---------- 第一步：发起 ----------
  async function handleStart() {
    const text = topic.value.trim()
    if (!text) {
      message.warning('请先填写文章选题')
      return
    }
    if (quotaExhausted.value) {
      message.warning('今日免费创作额度已用完，升级会员可无限创作')
      return
    }
    submitting.value = true
    try {
      const newTaskId = await generateArticle(text, style.value || undefined, imageSources.value)
      taskId.value = newTaskId
      stream.reset()
      phase.value = 'TITLE_GENERATING'
      // 写进 query，刷新后可以恢复到当前步骤
      router.replace({ path: '/passage/edit', query: { taskId: newTaskId } })
      // 生成成功即占用一次额度，立即刷新配额展示
      void fetchQuota()
      await stream.start(newTaskId, handlers)
    } catch (error) {
      message.error(error instanceof Error ? error.message : '发起生成失败')
    } finally {
      submitting.value = false
    }
  }

  // ---------- 第二步：确认标题 ----------
  async function handleConfirmTitle() {
    if (!titleDraft.mainTitle.trim()) {
      message.warning('主标题不能为空')
      return
    }
    submitting.value = true
    try {
      await subscribeThen(() =>
        confirmTitle(taskId.value, {
          mainTitle: titleDraft.mainTitle.trim(),
          subTitle: titleDraft.subTitle.trim(),
        }),
      )
      phase.value = 'OUTLINE_GENERATING'
    } catch (error) {
      stream.stop()
      phase.value = 'WAIT_TITLE'
      message.error(error instanceof Error ? error.message : '确认标题失败')
    } finally {
      submitting.value = false
    }
  }

  // ---------- 第三步：确认大纲 ----------
  async function handleConfirmOutline() {
    const sections = outlineDraft.value
      .map((item) => ({
        title: item.title.trim(),
        points: item.points.map((point) => point.trim()).filter(Boolean),
      }))
      .filter((item) => item.title)

    if (!sections.length) {
      message.warning('至少保留一个章节')
      return
    }
    submitting.value = true
    try {
      await subscribeThen(() => confirmOutline(taskId.value, sections))
      phase.value = 'CONTENT_GENERATING'
    } catch (error) {
      stream.stop()
      phase.value = 'WAIT_OUTLINE'
      message.error(error instanceof Error ? error.message : '确认大纲失败')
    } finally {
      submitting.value = false
    }
  }

  // ---------- 第四步：确认正文 ----------
  async function handleConfirmContent() {
    if (!contentDraft.value.trim()) {
      message.warning('正文不能为空')
      return
    }
    submitting.value = true
    try {
      await subscribeThen(() => confirmContent(taskId.value, contentDraft.value))
      phase.value = 'IMAGE_GENERATING'
    } catch (error) {
      stream.stop()
      phase.value = 'WAIT_CONTENT'
      message.error(error instanceof Error ? error.message : '确认正文失败')
    } finally {
      submitting.value = false
    }
  }

  // ---------- 大纲编辑 ----------
  function addSection() {
    outlineDraft.value.push({ title: '', points: [''] })
  }

  function removeSection(index: number) {
    outlineDraft.value.splice(index, 1)
  }

  function moveSection(index: number, delta: number) {
    const target = index + delta
    if (target < 0 || target >= outlineDraft.value.length) {
      return
    }
    const [item] = outlineDraft.value.splice(index, 1)
    if (!item) {
      return
    }
    outlineDraft.value.splice(target, 0, item)
  }

  function addPoint(sectionIndex: number) {
    outlineDraft.value[sectionIndex]?.points.push('')
  }

  function removePoint(sectionIndex: number, pointIndex: number) {
    outlineDraft.value[sectionIndex]?.points.splice(pointIndex, 1)
  }

  function toggleImageSource(value: string, disabled?: boolean) {
    if (disabled || busy.value) {
      return
    }
    const index = imageSources.value.indexOf(value)
    if (index >= 0) {
      imageSources.value.splice(index, 1)
    } else {
      imageSources.value.push(value)
    }
  }

  /** 点击热门选题：只在选题步骤生效，避免覆盖已提交的任务 */
  function handleSelectTopic(value: string) {
    if (busy.value || view.value !== 'topic') {
      return
    }
    topic.value = value
  }

  onMounted(async () => {
    void fetchQuota()
    try {
      styleOptions.value = await listArticleStyles()
    } catch {
      styleOptions.value = []
    }

    if (!taskId.value) {
      return
    }
    const article = await refreshArticle()
    if (!article) {
      taskId.value = ''
      message.warning('文章不存在或已被删除')
      return
    }
    // 服务重启 / 刷新时任务仍卡在生成中，重新订阅等结果
    if (phase.value.endsWith('_GENERATING')) {
      await stream.start(taskId.value, handlers)
    }
  })

  onBeforeUnmount(stream.stop)
</script>

<template>
  <div class="flow-page">
    <!-- 左：创作流程（生成 → 确认交替） -->
    <aside class="flow-panel">
      <h3 class="flow-heading">创作流程</h3>
      <p class="flow-sub">每一步确认后才继续</p>
      <ol class="flow-list">
        <li
          v-for="(step, index) in FLOW_STEPS"
          :key="step.title"
          class="flow-item"
          :class="{ active: index === activeFlowIndex, done: index < activeFlowIndex }"
        >
          <span class="flow-index">{{ index + 1 }}</span>
          <span class="flow-text">
            <span class="flow-title">{{ step.title }}</span>
            <span class="flow-desc">{{ step.desc }}</span>
          </span>
        </li>
      </ol>
    </aside>

    <!-- 中：创作区 -->
    <main class="creation-main">
      <a-card :bordered="false" class="flow-card">
      <a-steps
        v-if="taskId"
        class="steps"
        size="small"
        :current="currentStep"
        :items="STEP_ITEMS"
      />

      <!-- 1. 选题 -->
      <div v-if="view === 'topic'" class="panel">
        <h2 class="panel-title">创作新文章</h2>
        <p class="panel-sub">AI 出稿后由你修改确认，确认即生效，不会重新生成</p>

        <a-textarea
          v-model:value="topic"
          :rows="5"
          :maxlength="500"
          show-count
          :disabled="busy"
          placeholder="请输入文章选题，例如：2026年AI如何改变职场"
        />

        <div class="field">
          <div class="field-label">文章风格</div>
          <div class="chips">
            <button
              v-for="item in chatStyleChips"
              :key="item.value || 'default'"
              type="button"
              class="chip"
              :class="{ selected: style === item.value }"
              @click="style = item.value"
            >
              {{ item.text }}
            </button>
          </div>
        </div>

        <div class="field">
          <div class="field-label">
            配图方式
            <span class="hint">
              {{ unlimited ? '（不选表示不限制）' : '（不选则使用免费配图方式）' }}
            </span>
          </div>
          <div class="chips">
            <button
              v-for="item in imageMethodOptions"
              :key="item.value"
              type="button"
              class="chip"
              :class="{
                selected: imageSources.includes(item.value),
                disabled: item.disabled,
                locked: item.locked,
              }"
              :disabled="item.disabled"
              :title="item.title"
              @click="toggleImageSource(item.value, item.disabled)"
            >
              {{ item.label }}
              <span v-if="item.locked" class="lock-tag">VIP</span>
            </button>
          </div>
          <p v-if="!unlimited" class="vip-hint">
            <CrownOutlined />
            表情包、SVG 为会员专享，<router-link to="/vip">升级会员</router-link> 解锁全部配图方式
          </p>
        </div>

        <div class="quota-inline">
          <template v-if="unlimited">
            <CrownOutlined class="quota-crown" />
            会员权益：今日创作不限次数
          </template>
          <template v-else>
            今日剩余 <strong>{{ quotaRemaining }}</strong> / {{ quotaTotal }} 次
            <router-link to="/vip">升级会员不限次</router-link>
          </template>
        </div>

        <a-alert
          v-if="quotaExhausted"
          type="warning"
          show-icon
          class="quota-alert"
          message="今日免费额度已用完"
          description="普通用户每天可创作 10 篇，升级会员后可无限创作。"
        >
          <template #action>
            <a-button size="small" type="primary" @click="router.push('/vip')">升级会员</a-button>
          </template>
        </a-alert>

        <a-button
          type="primary"
          size="large"
          block
          class="submit"
          :loading="submitting"
          :disabled="!topic.trim() || quotaExhausted"
          @click="handleStart"
        >
          开始创作
        </a-button>
      </div>

      <!-- 2. 生成中：实时输出（标题是结构化调用不流式；大纲 / 正文逐字输出） -->
      <div v-else-if="view.endsWith('-loading') || view === 'image'" class="panel center">
        <a-spin size="large" />
        <p class="loading-text">{{ stage || '模型正在生成，请稍候...' }}</p>

        <div
          v-if="outlineRaw || content || images.length || coverImage"
          ref="contentBox"
          class="stream-box"
        >
          <!-- 大纲阶段直接展示模型原文：能逐字看到输出，也不会漏掉要点 -->
          <pre v-if="outlineRaw && !content" class="stream-text">{{ outlineRaw }}</pre>

          <MarkdownBody v-if="content" :content="content" font-size="14px" />

          <div v-if="images.length || coverImage" class="image-area">
            <img v-if="coverImage" :src="coverImage" alt="封面图" class="cover" />
            <div class="image-list">
              <a-image v-for="img in images" :key="img.position" :src="img.url" :width="140" />
            </div>
          </div>
        </div>
      </div>

      <!-- 3. 改标题 -->
      <div v-else-if="view === 'title-edit'" class="panel">
        <h2 class="panel-title">AI 标题，可直接修改</h2>
        <p class="panel-sub">确认后会用你改后的标题生成大纲</p>

        <a-input v-model:value="titleDraft.mainTitle" addon-before="主标题" class="line" />
        <a-input v-model:value="titleDraft.subTitle" addon-before="副标题" class="line" />

        <a-button type="primary" :loading="submitting" @click="handleConfirmTitle">
          确认标题，生成大纲
        </a-button>
      </div>

      <!-- 4. 改大纲 -->
      <div v-else-if="view === 'outline-edit'" class="panel">
        <h2 class="panel-title">AI 大纲，可直接修改</h2>
        <p class="panel-sub">确认后会用你改后的大纲生成正文</p>

        <div v-for="(section, index) in outlineDraft" :key="index" class="section">
          <div class="section-head">
            <span class="section-index">{{ index + 1 }}</span>
            <a-input v-model:value="section.title" placeholder="章节标题" />
            <a-button size="small" :disabled="index === 0" @click="moveSection(index, -1)">
              上移
            </a-button>
            <a-button
              size="small"
              :disabled="index === outlineDraft.length - 1"
              @click="moveSection(index, 1)"
            >
              下移
            </a-button>
            <a-button size="small" danger @click="removeSection(index)">删除</a-button>
          </div>

          <div v-for="(_point, pointIndex) in section.points" :key="pointIndex" class="point">
            <a-input v-model:value="section.points[pointIndex]" placeholder="要点" />
            <a-button size="small" @click="removePoint(index, pointIndex)">删除</a-button>
          </div>

          <a-button size="small" type="dashed" @click="addPoint(index)">+ 要点</a-button>
        </div>

        <a-button size="small" type="dashed" block class="add-section" @click="addSection">
          + 添加章节
        </a-button>

        <a-button type="primary" :loading="submitting" @click="handleConfirmOutline">
          确认大纲，生成正文
        </a-button>
      </div>

      <!-- 5. 改正文 -->
      <div v-else-if="view === 'content-edit'" class="panel">
        <h2 class="panel-title">AI 正文，可直接修改</h2>
        <p class="panel-sub">
          请保留 <code>## 章节标题</code>，配图会按章节标题定位
        </p>

        <div class="editor">
          <a-textarea v-model:value="contentDraft" :rows="26" class="editor-input" />
          <div class="editor-preview">
            <MarkdownBody :content="contentDraft" font-size="14px" />
          </div>
        </div>

        <a-button type="primary" :loading="submitting" @click="handleConfirmContent">
          确认正文，生成配图
        </a-button>
      </div>

      <!-- 6. 完成 -->
      <div v-else-if="view === 'done'" class="panel center">
        <a-result status="success" title="文章已完成" sub-title="可以查看完整文章或导出 PDF" />
        <a-space>
          <a-button type="primary" @click="router.push(`/passage/full/${taskId}`)">
            查看完整文章
          </a-button>
          <a-button @click="router.push('/passage')">返回列表</a-button>
        </a-space>
      </div>

      <!-- 7. 失败 -->
      <div v-else-if="view === 'failed'" class="panel">
        <a-result status="error" title="生成失败" :sub-title="errorMessage || '请返回列表重新创建'">
          <template #extra>
            <a-button @click="router.push('/passage')">返回列表</a-button>
          </template>
        </a-result>
      </div>

      <a-alert
        v-if="errorMessage && view !== 'failed'"
        class="alert"
        type="error"
        show-icon
        :message="errorMessage"
      />
      </a-card>
    </main>

    <!-- 右：配额 / 热门选题 / 爆款技巧 -->
    <aside class="side-panel">
      <TopicInsights
        :quota-total="quotaTotal"
        :quota-remaining="quotaRemaining"
        :unlimited="unlimited"
        :loading="quotaLoading"
        @select-topic="handleSelectTopic"
      />
    </aside>
  </div>
</template>

<style scoped>
  .flow-page {
    display: grid;
    grid-template-columns: 220px minmax(0, 1fr) 264px;
    align-items: start;
    gap: 24px;
    max-width: 1360px;
    margin: 0 auto;
    padding-bottom: 24px;
  }

  .creation-main {
    min-width: 0;
  }

  .flow-card {
    border-radius: 12px;
  }

  .steps {
    margin-bottom: 28px;
  }

  /* ---------- 左侧流程 ---------- */
  .flow-panel {
    position: sticky;
    top: 88px;
    padding: 4px 0 16px;
    border-right: 1px solid #f0f0f0;
  }

  .flow-heading {
    margin: 0;
    font-size: 15px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
  }

  .flow-sub {
    margin: 4px 0 20px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .flow-list {
    display: flex;
    flex-direction: column;
    gap: 20px;
    margin: 0;
    padding: 0 16px 0 0;
    list-style: none;
  }

  .flow-item {
    display: flex;
    gap: 10px;
    align-items: flex-start;
  }

  .flow-index {
    flex: none;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 22px;
    height: 22px;
    margin-top: 1px;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
    background: #f5f5f5;
    border: 1px solid #e8e8e8;
    border-radius: 50%;
  }

  .flow-text {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }

  .flow-title {
    font-size: 13px;
    color: rgba(0, 0, 0, 0.65);
  }

  .flow-desc {
    font-size: 11px;
    line-height: 1.5;
    color: rgba(0, 0, 0, 0.35);
  }

  .flow-item.active .flow-index {
    color: #fff;
    background: #52c41a;
    border-color: #52c41a;
    box-shadow: 0 0 0 3px rgba(82, 196, 26, 0.18);
  }

  .flow-item.active .flow-title {
    font-weight: 600;
    color: rgba(0, 0, 0, 0.88);
  }

  .flow-item.active .flow-desc {
    color: rgba(0, 0, 0, 0.5);
  }

  .flow-item.done .flow-index {
    color: #52c41a;
    background: #f6ffed;
    border-color: #b7eb8f;
  }

  /* ---------- 右侧面板 ---------- */
  .side-panel {
    position: sticky;
    top: 88px;
  }

  .panel {
    display: flex;
    flex-direction: column;
    gap: 14px;
  }

  .panel.center {
    align-items: center;
    padding: 32px 0;
    text-align: center;
  }

  .panel-title {
    margin: 0;
    font-size: 20px;
    color: rgba(0, 0, 0, 0.88);
  }

  .panel-sub {
    margin: 0;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.45);
  }

  .field-label {
    margin-bottom: 8px;
    font-size: 13px;
    font-weight: 600;
    color: rgba(0, 0, 0, 0.75);
  }

  .hint {
    font-weight: 400;
    color: rgba(0, 0, 0, 0.4);
  }

  .vip-hint {
    display: flex;
    align-items: center;
    gap: 4px;
    margin: 8px 0 0;
    font-size: 12px;
    color: rgba(0, 0, 0, 0.45);
  }

  .vip-hint a {
    color: #fa8c16;
  }

  .quota-inline {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.65);
  }

  .quota-inline strong {
    color: #fa8c16;
  }

  .quota-inline a {
    color: #fa8c16;
  }

  .quota-crown {
    color: #fa8c16;
  }

  .quota-alert {
    margin-top: 4px;
  }

  .chips {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
  }

  .chip {
    padding: 5px 16px;
    font-size: 13px;
    color: rgba(0, 0, 0, 0.7);
    background: #fff;
    border: 1px solid #d9d9d9;
    border-radius: 16px;
    cursor: pointer;
    transition: all 0.2s;
  }

  .chip:hover {
    color: #52c41a;
    border-color: #95de64;
  }

  .chip.selected {
    color: #52c41a;
    background: #f6ffed;
    border-color: #52c41a;
  }

  .chip.disabled {
    color: rgba(0, 0, 0, 0.3);
    background: #fafafa;
    border-style: dashed;
    cursor: not-allowed;
  }

  .chip.disabled:hover {
    color: rgba(0, 0, 0, 0.3);
    border-color: #d9d9d9;
  }

  .lock-tag {
    margin-left: 4px;
    padding: 0 5px;
    font-size: 10px;
    line-height: 14px;
    color: #fa8c16;
    background: #fff7e6;
    border-radius: 7px;
  }

  .submit {
    height: 44px;
    margin-top: 8px;
  }

  .line {
    margin-bottom: 4px;
  }

  .loading-text {
    margin: 0;
    color: rgba(0, 0, 0, 0.65);
  }

  .stream-box {
    width: 100%;
    max-height: 460px;
    padding: 12px 16px;
    overflow: auto;
    text-align: left;
    background: #fafafa;
    border-radius: 8px;
  }

  .stream-text {
    margin: 0;
    font-family: Consolas, Monaco, monospace;
    font-size: 13px;
    line-height: 1.8;
    white-space: pre-wrap;
    word-break: break-word;
    color: rgba(0, 0, 0, 0.75);
  }

  .image-area {
    width: 100%;
  }

  .cover {
    width: 100%;
    max-height: 320px;
    object-fit: cover;
    border-radius: 8px;
    margin-bottom: 12px;
  }

  .image-list {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
  }

  .section {
    display: flex;
    flex-direction: column;
    gap: 8px;
    padding: 12px;
    background: #fafafa;
    border-radius: 8px;
  }

  .section-head {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .section-index {
    flex: none;
    width: 22px;
    height: 22px;
    font-size: 12px;
    line-height: 22px;
    text-align: center;
    color: #fff;
    background: #52c41a;
    border-radius: 50%;
  }

  .point {
    display: flex;
    gap: 8px;
    padding-left: 30px;
  }

  .add-section {
    margin-bottom: 4px;
  }

  .editor {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: 16px;
  }

  .editor-input {
    font-family: Consolas, Monaco, monospace;
    font-size: 13px;
  }

  .editor-preview {
    max-height: 620px;
    padding: 12px 16px;
    overflow: auto;
    background: #fafafa;
    border-radius: 8px;
  }

  .alert {
    margin-top: 16px;
  }

  @media (max-width: 1200px) {
    .flow-page {
      grid-template-columns: 200px minmax(0, 1fr);
    }

    .side-panel {
      display: none;
    }
  }

  @media (max-width: 900px) {
    .flow-page {
      grid-template-columns: minmax(0, 1fr);
    }

    .flow-panel {
      display: none;
    }

    .editor {
      grid-template-columns: minmax(0, 1fr);
    }
  }
</style>
