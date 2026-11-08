<script setup lang="ts">
  import { computed, onMounted, reactive, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { message } from 'ant-design-vue'
  import { createPassage, generatePassage, getPassage, updatePassage } from '@/service/passage'

  const route = useRoute()
  const router = useRouter()

  /** 段落 id，编辑态存在 */
  const passageId = computed(() => {
    const raw = route.params.id
    const id = Number(raw)
    return Number.isFinite(id) && id > 0 ? id : undefined
  })

  const isEdit = computed(() => passageId.value !== undefined)

  const form = reactive({
    title: '',
    content: '',
    prompt: '',
    model: 'default',
  })

  const loading = ref(false)
  const saving = ref(false)
  const generating = ref(false)

  /** 可选模型，实际取值以后端配置为准 */
  const modelOptions = [
    { value: 'default', label: '默认模型' },
    { value: 'gpt-4o-mini', label: 'gpt-4o-mini' },
    { value: 'deepseek-chat', label: 'deepseek-chat' },
    { value: 'qwen-plus', label: 'qwen-plus' },
  ]

  async function loadDetail() {
    if (!passageId.value) {
      return
    }
    loading.value = true
    try {
      const detail = await getPassage(passageId.value)
      form.title = detail?.title ?? ''
      form.content = detail?.content ?? ''
      form.prompt = detail?.prompt ?? ''
      form.model = detail?.model ?? 'default'
    } catch (error) {
      message.error(error instanceof Error ? error.message : '段落详情加载失败')
    } finally {
      loading.value = false
    }
  }

  async function handleGenerate() {
    if (!form.prompt.trim()) {
      message.warning('请先填写提示词')
      return
    }
    generating.value = true
    try {
      const content = await generatePassage({
        prompt: form.prompt,
        model: form.model === 'default' ? undefined : form.model,
      })
      form.content = content ?? ''
      if (!form.title) {
        form.title = form.prompt.slice(0, 20)
      }
      message.success('生成完成，可继续手动润色')
    } catch (error) {
      message.error(error instanceof Error ? error.message : 'AI 生成失败')
    } finally {
      generating.value = false
    }
  }

  async function handleSave() {
    if (!form.title.trim()) {
      message.warning('请填写标题')
      return
    }
    if (!form.content.trim()) {
      message.warning('请填写内容')
      return
    }
    saving.value = true
    try {
      const payload = {
        id: passageId.value,
        title: form.title,
        content: form.content,
        prompt: form.prompt,
        model: form.model === 'default' ? undefined : form.model,
      }
      if (isEdit.value) {
        await updatePassage(payload)
        message.success('保存成功')
      } else {
        await createPassage(payload)
        message.success('创建成功')
      }
      router.push('/passage')
    } catch (error) {
      message.error(error instanceof Error ? error.message : '保存失败')
    } finally {
      saving.value = false
    }
  }

  onMounted(loadDetail)
</script>

<template>
  <div class="page">
    <a-card :bordered="false" :loading="loading">
      <template #title>
        <div class="card-title">
          <span>{{ isEdit ? '编辑段落' : '新建段落' }}</span>
          <a-button size="small" @click="router.back()">返回</a-button>
        </div>
      </template>

      <a-form layout="vertical">
        <a-form-item label="标题">
          <a-input v-model:value="form.title" placeholder="给这段内容起个名字" allow-clear />
        </a-form-item>

        <a-form-item label="提示词">
          <a-textarea
            v-model:value="form.prompt"
            :rows="3"
            placeholder="描述你想要的段落，例如：写一段介绍 Spring Boot 依赖注入的短文"
            allow-clear
          />
        </a-form-item>

        <a-form-item label="模型">
          <a-select v-model:value="form.model" :options="modelOptions" style="width: 220px" />
          <a-button
            type="primary"
            style="margin-left: 12px"
            :loading="generating"
            @click="handleGenerate"
          >
            AI 生成
          </a-button>
        </a-form-item>

        <a-form-item label="正文">
          <a-textarea
            v-model:value="form.content"
            :rows="14"
            placeholder="生成的内容会填到这里，也可以直接手写"
            allow-clear
          />
        </a-form-item>

        <a-form-item>
          <a-space>
            <a-button type="primary" :loading="saving" @click="handleSave">保存</a-button>
            <a-button @click="router.push('/passage')">取消</a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </a-card>
  </div>
</template>

<style scoped>
  .page {
    max-width: 900px;
    margin: 0 auto;
  }

  .card-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }
</style>
