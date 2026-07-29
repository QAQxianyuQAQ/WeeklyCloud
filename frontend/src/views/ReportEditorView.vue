<script setup lang="ts">
import {
  ArrowLeft,
  Building2,
  Check,
  CloudUpload,
  Eye,
  FilePenLine,
  Globe2,
  ImagePlus,
  LockKeyhole,
  RotateCcw,
  Save,
  Send,
  Trash2,
  X,
} from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import {
  ApiError,
  departmentsApi,
  mediaApi,
  reportsApi,
  type Department,
  type Media,
  type ReportDetail,
  type ReportSections,
  type Visibility,
} from '@/api'
import CloudLoader from '@/components/CloudLoader.vue'
import MarkdownContent from '@/components/MarkdownContent.vue'
import SectionEditor from '@/components/SectionEditor.vue'
import {
  cleanupExpiredDrafts,
  getDraft,
  removeDraft,
  saveDraft,
  type ReportDraft,
} from '@/composables/draftDb'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'
import { formatDateTime, isoWeekMonday, weekLabel } from '@/utils/date'

interface FailedUpload { file: File; message: string }
interface UploadingFile { id: string; name: string; progress: number }

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const ui = useUiStore()
const isEdit = computed(() => route.name === 'report-edit')
const reportId = computed(() => String(route.params.id ?? ''))
const loading = ref(isEdit.value)
const loadError = ref('')
const submitting = ref(false)
const departments = ref<Department[]>([])
const media = ref<Media[]>([])
const uploadedThisSession = new Set<string>()
const uploadingFiles = ref<UploadingFile[]>([])
const failedUploads = ref<FailedUpload[]>([])
const fileInput = ref<HTMLInputElement | null>(null)
const dragActive = ref(false)
const previewOnMobile = ref(false)
const dirty = ref(false)
const hydrated = ref(false)
const version = ref(0)
const pendingDraft = ref<ReportDraft | null>(null)
const draftStatus = ref<'idle' | 'saving' | 'saved' | 'error'>('idle')
const draftSavedAt = ref<number | null>(null)
const submitError = ref('')
const versionConflict = ref(false)
const fieldErrors = reactive({ title: '', sections: '', tags: '', week: '' })
let autosaveTimer: number | undefined
let draftSaveQueue: Promise<boolean> = Promise.resolve(true)

const form = reactive({
  title: '',
  weekStart: isoWeekMonday(),
  departmentId: session.user?.department.id ?? '',
  tagsInput: '',
  visibility: 'ALL' as Visibility,
  sections: {
    progress: '',
    problem: '',
    noBlock: false,
    plan: '',
    idea: '',
  } as ReportSections,
})

const bodyLength = computed(() => Array.from(
  form.sections.progress + form.sections.problem + form.sections.plan + form.sections.idea,
).length)
const tags = computed(() => Array.from(new Set(
  form.tagsInput.split(/[,，]/).map((tag) => tag.trim().replace(/^#/, '')).filter(Boolean),
)))
const draftLabel = computed(() => {
  if (draftStatus.value === 'saving') return '正在保存草稿'
  if (draftStatus.value === 'saved') return `草稿已保存${draftSavedAt.value ? ` · ${formatDateTime(new Date(draftSavedAt.value))}` : ''}`
  if (draftStatus.value === 'error') return '草稿保存失败'
  return '每 15 秒自动保存到本机'
})
const canChangeDepartment = computed(() => session.user?.role === 'ADMIN')

watch(form, () => {
  if (hydrated.value) dirty.value = true
}, { deep: true })

function resetErrors() {
  fieldErrors.title = ''
  fieldErrors.sections = ''
  fieldErrors.tags = ''
  fieldErrors.week = ''
  submitError.value = ''
  versionConflict.value = false
}

function normalizeWeek() {
  const parsed = new Date(`${form.weekStart}T12:00:00`)
  if (Number.isNaN(parsed.getTime())) return
  form.weekStart = isoWeekMonday(parsed)
}

function fillFromReport(report: ReportDetail) {
  hydrated.value = false
  form.title = report.title
  form.weekStart = report.weekStart
  form.departmentId = report.department.id
  form.tagsInput = report.tags.join(', ')
  form.visibility = report.visibility
  Object.assign(form.sections, report.sections)
  media.value = [...report.media]
  version.value = report.version
  requestAnimationFrame(() => {
    dirty.value = false
    hydrated.value = true
  })
}

function fillFromDraft(draft: ReportDraft) {
  hydrated.value = false
  form.title = draft.title
  form.weekStart = draft.weekStart
  form.departmentId = draft.departmentId
  form.tagsInput = draft.tags.join(', ')
  form.visibility = draft.visibility
  Object.assign(form.sections, draft.sections)
  media.value = [...(draft.media ?? [])]
  requestAnimationFrame(() => {
    dirty.value = true
    hydrated.value = true
  })
  pendingDraft.value = null
  ui.toast('未完成的草稿已恢复', 'success')
}

async function discardPendingDraft() {
  if (!session.user || !pendingDraft.value) return
  await removeDraft(session.user.id, pendingDraft.value.weekStart)
  pendingDraft.value = null
  ui.toast('本地草稿已丢弃', 'info')
}

function draftPayload() {
  if (!session.user) return null
  return {
    userId: session.user.id,
    weekStart: form.weekStart,
    title: form.title,
    departmentId: form.departmentId,
    sections: { ...form.sections },
    tags: tags.value,
    visibility: form.visibility,
    media: media.value.map((item) => ({ ...item })),
  }
}

function persistDraft(manual = false): Promise<boolean> {
  const draft = draftPayload()
  if (!draft || (!form.title.trim() && bodyLength.value === 0)) return Promise.resolve(true)
  const saveOperation = draftSaveQueue.then(async () => {
    draftStatus.value = 'saving'
    try {
      await saveDraft(draft)
      draftSavedAt.value = Date.now()
      draftStatus.value = 'saved'
      if (manual) ui.toast('草稿已保存到本机', 'success')
      return true
    } catch {
      draftStatus.value = 'error'
      if (manual) ui.toast('草稿保存失败，请检查浏览器存储权限', 'error')
      return false
    }
  })
  draftSaveQueue = saveOperation
  return saveOperation
}

function toggleNoBlock(checked: boolean) {
  form.sections.noBlock = checked
  if (checked) form.sections.problem = ''
}

function validate() {
  resetErrors()
  if (!form.title.trim()) fieldErrors.title = '请填写标题'
  if (Array.from(form.title.trim()).length > 40) fieldErrors.title = '标题不能超过 40 字'
  if (!/^\d{4}-\d{2}-\d{2}$/.test(form.weekStart)) fieldErrors.week = '请选择有效周期'
  if (!form.sections.progress.trim()) fieldErrors.sections = '本周进展不能为空'
  else if (!form.sections.plan.trim()) fieldErrors.sections = '下周计划不能为空'
  else if (!form.sections.problem.trim() && !form.sections.noBlock) fieldErrors.sections = '问题留空时，需要勾选“本周无阻塞”'
  else if (bodyLength.value < 50 || bodyLength.value > 5000) fieldErrors.sections = `四段正文当前 ${bodyLength.value} 字，需为 50-5000 字`
  if (tags.value.length > 8) fieldErrors.tags = '最多添加 8 个标签'
  else if (tags.value.some((tag) => Array.from(tag).length > 20)) fieldErrors.tags = '单个标签不能超过 20 字'
  if (media.value.length > 5) submitError.value = '最多上传 5 张图片'
  return !fieldErrors.title && !fieldErrors.week && !fieldErrors.sections && !fieldErrors.tags && !submitError.value
}

async function submit() {
  if (submitting.value || uploadingFiles.value.length || !validate()) {
    if (uploadingFiles.value.length) ui.toast('请等待图片上传完成', 'error')
    return
  }
  submitting.value = true
  submitError.value = ''
  try {
    await draftSaveQueue
    const payload = {
      weekStart: form.weekStart,
      title: form.title.trim(),
      departmentId: form.departmentId,
      sections: { ...form.sections },
      tags: tags.value,
      visibility: form.visibility,
      mediaIds: media.value.map((item) => item.id),
    }
    const result = isEdit.value
      ? await reportsApi.update(reportId.value, { version: version.value, ...payload })
      : await reportsApi.create(payload)
    dirty.value = false
    if (session.user) await removeDraft(session.user.id, form.weekStart).catch(() => undefined)
    ui.toast(isEdit.value ? '周报修改已保存' : '周报发布成功', 'success')
    await router.replace({ name: 'report-detail', params: { id: result.id } })
  } catch (reason) {
    if (reason instanceof ApiError) {
      if (reason.code === 'REPORT_WEEK_CONFLICT') submitError.value = '这一自然周已经有一份周报，请前往“我写的”编辑原周报。'
      else if (reason.code === 'EDIT_WINDOW_EXPIRED') submitError.value = '当前周报已超出允许编辑的时间窗口。'
      else if (reason.status === 409) {
        await persistDraft()
        versionConflict.value = true
        submitError.value = '周报已在其他页面被修改。当前内容已保存为本地草稿，请加载最新版后再选择恢复。'
      }
      else submitError.value = reason.message
      if (reason.details.length) {
        for (const detail of reason.details) {
          if (detail.field === 'title') fieldErrors.title = detail.reason
          if (detail.field?.startsWith('sections')) fieldErrors.sections = detail.reason
        }
      }
    } else submitError.value = '网络连接失败，内容仍保存在编辑器和本地草稿中。'
    ui.toast(submitError.value, 'error')
  } finally { submitting.value = false }
}

function selectFiles() { fileInput.value?.click() }

async function reloadAfterConflict() {
  versionConflict.value = false
  submitError.value = ''
  await initialize()
}

async function handleFiles(files: FileList | File[]) {
  const candidates = Array.from(files)
  const available = Math.max(0, 5 - media.value.length - uploadingFiles.value.length)
  if (candidates.length > available) ui.toast(`还可以上传 ${available} 张图片`, 'error')
  for (const file of candidates.slice(0, available)) await uploadFile(file)
  if (fileInput.value) fileInput.value.value = ''
}

async function uploadFile(file: File) {
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    failedUploads.value.push({ file, message: '仅支持 jpg、png、webp' })
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    failedUploads.value.push({ file, message: '图片不能超过 5 MiB' })
    return
  }
  const upload = { id: crypto.randomUUID(), name: file.name, progress: 0 }
  uploadingFiles.value.push(upload)
  failedUploads.value = failedUploads.value.filter((item) => item.file !== file)
  try {
    const uploaded = await mediaApi.uploadImage(file, {
      idempotencyKey: crypto.randomUUID(),
      onProgress: (progress) => {
        const active = uploadingFiles.value.find((item) => item.id === upload.id)
        if (active) active.progress = progress
      },
    })
    media.value.push(uploaded)
    uploadedThisSession.add(uploaded.id)
    dirty.value = true
  } catch (reason) {
    failedUploads.value.push({ file, message: reason instanceof ApiError ? reason.message : '上传失败' })
  } finally { uploadingFiles.value = uploadingFiles.value.filter((item) => item.id !== upload.id) }
}

async function removeImage(item: Media) {
  media.value = media.value.filter((mediaItem) => mediaItem.id !== item.id)
  if (uploadedThisSession.has(item.id)) {
    await mediaApi.remove(item.id).catch(() => undefined)
    uploadedThisSession.delete(item.id)
  }
  dirty.value = true
}

function dropFiles(event: DragEvent) {
  dragActive.value = false
  if (event.dataTransfer?.files.length) void handleFiles(event.dataTransfer.files)
}

async function initialize() {
  loading.value = isEdit.value
  loadError.value = ''
  try {
    departments.value = await departmentsApi.list()
    if (!form.departmentId) form.departmentId = session.user?.department.id ?? departments.value[0]?.id ?? ''
    let currentWeek = form.weekStart
    if (isEdit.value) {
      const existing = await reportsApi.get(reportId.value)
      if (!existing.permissions.canEdit) throw new ApiError({ code: 'FORBIDDEN', message: '无权编辑这份周报', status: 403 })
      fillFromReport(existing)
      currentWeek = existing.weekStart
    } else {
      hydrated.value = true
      dirty.value = false
    }
    if (session.user) pendingDraft.value = await getDraft(session.user.id, currentWeek) ?? null
  } catch (reason) {
    loadError.value = reason instanceof ApiError ? reason.message : '编辑器加载失败，请稍后重试'
  } finally { loading.value = false }
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (!dirty.value || submitting.value) return
  void persistDraft()
  event.preventDefault()
  event.returnValue = ''
}

onMounted(() => {
  void cleanupExpiredDrafts()
  void initialize()
  autosaveTimer = window.setInterval(() => { if (dirty.value && !submitting.value) void persistDraft() }, 15_000)
  window.addEventListener('beforeunload', beforeUnload)
})

onBeforeUnmount(() => {
  window.clearInterval(autosaveTimer)
  window.removeEventListener('beforeunload', beforeUnload)
})

onBeforeRouteLeave(async () => {
  if (!dirty.value || submitting.value) return true
  if (!window.confirm('还有未发布的修改，确定离开编辑器吗？离开前会将当前内容保存到本机。')) return false
  const saved = await persistDraft()
  if (!saved) ui.toast('草稿未能保存，已留在编辑器中', 'error')
  return saved
})
</script>

<template>
  <div class="page editor-page">
    <header class="editor-heading">
      <div>
        <button class="back-link" type="button" @click="router.back()"><ArrowLeft :size="16" /> 返回</button>
        <p class="eyebrow">Structured weekly report</p>
        <h1 class="page-title">{{ isEdit ? '编辑周报' : '写周报' }}</h1>
      </div>
      <div class="editor-status" :class="draftStatus"><span />{{ draftLabel }}</div>
    </header>

    <CloudLoader v-if="loading" />
    <section v-else-if="loadError" class="load-error paper-panel"><h2>编辑器没有准备好</h2><p>{{ loadError }}</p><button class="btn btn-primary" type="button" @click="initialize"><RotateCcw :size="17" /> 重试</button></section>

    <template v-else>
      <div v-if="pendingDraft" class="draft-banner info-banner">
        <CloudUpload :size="22" /><div><strong>发现一份未完成草稿</strong><p>保存于 {{ formatDateTime(new Date(pendingDraft.updatedAt)) }}，可恢复标题、四段正文、标签与可见范围。</p></div>
        <button class="btn btn-secondary" type="button" @click="fillFromDraft(pendingDraft)">恢复</button>
        <button class="dismiss-draft" type="button" aria-label="丢弃草稿" @click="discardPendingDraft"><X :size="18" /></button>
      </div>

      <div class="mobile-mode" role="group" aria-label="编辑器视图">
        <button type="button" :aria-pressed="!previewOnMobile" @click="previewOnMobile = false"><FilePenLine :size="16" /> 编辑</button>
        <button type="button" :aria-pressed="previewOnMobile" @click="previewOnMobile = true"><Eye :size="16" /> 预览</button>
      </div>

      <div class="editor-layout">
        <form class="editor-form paper-panel" :class="{ 'mobile-hidden': previewOnMobile }" @submit.prevent="submit">
          <div class="basic-grid">
            <div class="field title-field">
              <label for="report-title">标题 <span>{{ Array.from(form.title).length }}/40</span></label>
              <input id="report-title" v-model="form.title" class="input" maxlength="40" placeholder="清晰描述本周最重要的进展" :aria-invalid="Boolean(fieldErrors.title)" aria-describedby="title-error" />
              <p id="title-error" class="field-error">{{ fieldErrors.title }}</p>
            </div>
            <div class="field">
              <label for="report-week">周期 <span>{{ weekLabel(form.weekStart) }}</span></label>
              <input id="report-week" v-model="form.weekStart" class="input" type="date" :aria-invalid="Boolean(fieldErrors.week)" aria-describedby="week-error" @change="normalizeWeek" />
              <p id="week-error" class="field-error">{{ fieldErrors.week }}</p>
            </div>
          </div>

          <div class="basic-grid">
            <div class="field">
              <label for="report-department">部门</label>
              <select id="report-department" v-model="form.departmentId" class="select" :disabled="!canChangeDepartment">
                <option v-for="department in departments" :key="department.id" :value="department.id">{{ department.name }}</option>
              </select>
              <p class="field-error">{{ canChangeDepartment ? '' : '普通成员按所在部门提交' }}</p>
            </div>
            <div class="field">
              <label for="report-tags">标签 <span>{{ tags.length }}/8</span></label>
              <input id="report-tags" v-model="form.tagsInput" class="input" placeholder="前端, 联调, 踩坑" aria-describedby="tags-error" :aria-invalid="Boolean(fieldErrors.tags)" />
              <p id="tags-error" class="field-error">{{ fieldErrors.tags }}</p>
            </div>
          </div>

          <fieldset class="visibility-field">
            <legend>可见范围</legend>
            <div class="visibility-options">
              <button type="button" :aria-pressed="form.visibility === 'ALL'" @click="form.visibility = 'ALL'"><Globe2 :size="18" /><span><strong>全院科协</strong><small>所有成员可读</small></span><Check v-if="form.visibility === 'ALL'" :size="17" /></button>
              <button type="button" :aria-pressed="form.visibility === 'DEPARTMENT'" @click="form.visibility = 'DEPARTMENT'"><Building2 :size="18" /><span><strong>仅本部门</strong><small>同部门成员可读</small></span><Check v-if="form.visibility === 'DEPARTMENT'" :size="17" /></button>
              <button type="button" :aria-pressed="form.visibility === 'PRIVATE'" @click="form.visibility = 'PRIVATE'"><LockKeyhole :size="18" /><span><strong>仅自己</strong><small>不计入提交率</small></span><Check v-if="form.visibility === 'PRIVATE'" :size="17" /></button>
            </div>
          </fieldset>

          <div class="sections-stack">
            <SectionEditor v-model="form.sections.progress" number="1" title="本周进展" tone="cyan" placeholder="完成了什么？结果如何？支持 Markdown。" />
            <SectionEditor v-model="form.sections.problem" number="2" title="遇到的问题" tone="red" placeholder="卡在哪里？需要谁的帮助？" :disabled="form.sections.noBlock" />
            <label class="no-block-option"><input :checked="form.sections.noBlock" type="checkbox" @change="toggleNoBlock(($event.target as HTMLInputElement).checked)" /> 本周无阻塞</label>
            <SectionEditor v-model="form.sections.plan" number="3" title="下周计划" tone="blue" placeholder="下一步的具体行动是什么？" />
            <SectionEditor v-model="form.sections.idea" number="4" title="想法与灵感" tone="yellow" placeholder="值得记住的新想法，可留空。" />
            <p class="body-total" :class="{ invalid: fieldErrors.sections }">四段正文 {{ bodyLength }}/5000 字 · 最少 50 字</p>
            <p v-if="fieldErrors.sections" class="field-error section-error" role="alert">{{ fieldErrors.sections }}</p>
          </div>

          <section class="upload-section" aria-labelledby="upload-heading">
            <header><div><h2 id="upload-heading">附图</h2><p>最多 5 张；单张不超过 5 MiB；支持 jpg、png、webp。</p></div><span>{{ media.length }}/5</span></header>
            <input ref="fileInput" class="sr-only" type="file" accept="image/jpeg,image/png,image/webp" multiple @change="handleFiles(($event.target as HTMLInputElement).files ?? [])" />
            <button class="drop-zone" :class="{ active: dragActive }" type="button" :disabled="media.length + uploadingFiles.length >= 5" @click="selectFiles" @dragenter.prevent="dragActive = true" @dragover.prevent @dragleave.prevent="dragActive = false" @drop.prevent="dropFiles">
              <ImagePlus :size="22" /><span>选择图片或拖到这里</span>
            </button>
            <div v-if="media.length" class="image-list">
              <figure v-for="item in media" :key="item.id"><img :src="item.url" :alt="item.altText || '待发布周报附图'" /><button type="button" aria-label="移除图片" @click="removeImage(item)"><Trash2 :size="15" /></button></figure>
            </div>
            <div v-if="uploadingFiles.length" class="uploading-list"><span v-for="item in uploadingFiles" :key="item.id"><CloudUpload :size="15" /> 正在上传 {{ item.name }}<i><b :style="{ width: `${item.progress}%` }" /></i><em>{{ item.progress }}%</em></span></div>
            <div v-if="failedUploads.length" class="failed-list"><div v-for="item in failedUploads" :key="`${item.file.name}-${item.file.size}`"><span>{{ item.file.name }} · {{ item.message }}</span><button type="button" @click="uploadFile(item.file)"><RotateCcw :size="14" /> 重试</button></div></div>
          </section>

          <div v-if="submitError" class="error-banner submit-error" role="alert"><span>{{ submitError }}</span><button v-if="versionConflict" type="button" @click="reloadAfterConflict"><RotateCcw :size="15" /> 加载最新版</button></div>
          <footer class="editor-actions">
            <button class="btn" type="button" :disabled="draftStatus === 'saving'" @click="persistDraft(true)"><Save :size="17" /> 保存草稿</button>
            <button class="btn btn-primary publish-button" type="submit" :disabled="submitting || Boolean(uploadingFiles.length)"><Send :size="17" /> {{ submitting ? '正在提交…' : (isEdit ? '保存修改' : '发布周报') }}</button>
          </footer>
        </form>

        <aside class="preview-panel paper-panel" :class="{ 'mobile-hidden': !previewOnMobile }" aria-label="实时预览">
          <header><span>LIVE PREVIEW</span><Eye :size="17" /></header>
          <article>
            <div class="preview-meta"><span>{{ departments.find((item) => item.id === form.departmentId)?.name || '部门' }}</span><span>{{ weekLabel(form.weekStart) }}</span></div>
            <h2>{{ form.title || '周报标题会显示在这里' }}</h2>
            <section><strong>01 本周进展</strong><MarkdownContent :source="form.sections.progress || '还没有填写内容。'" /></section>
            <section><strong>02 遇到的问题</strong><p v-if="form.sections.noBlock">本周无阻塞</p><MarkdownContent v-else :source="form.sections.problem || '还没有填写内容。'" /></section>
            <section><strong>03 下周计划</strong><MarkdownContent :source="form.sections.plan || '还没有填写内容。'" /></section>
            <section><strong>04 想法与灵感</strong><MarkdownContent :source="form.sections.idea || '还没有填写内容。'" /></section>
          </article>
        </aside>
      </div>
    </template>
  </div>
</template>

<style scoped>
.editor-page { width: min(100% - 32px, 1320px); }
.editor-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; margin-bottom: 20px; }
.back-link { display: inline-flex; align-items: center; gap: 6px; color: var(--mist); border: 0; background: transparent; padding: 5px 0; font-size: 11px; font-weight: 800; cursor: pointer; }
.editor-status { display: flex; align-items: center; gap: 7px; color: var(--mist); font-size: 11px; font-weight: 700; }
.editor-status > span { width: 8px; height: 8px; border-radius: 50%; background: var(--electric-cyan); animation: soft-pulse 1.8s infinite; }
.editor-status.error > span { background: var(--pop-red); }
.load-error { display: grid; min-height: 350px; place-items: center; align-content: center; gap: 10px; padding: 30px; text-align: center; }
.load-error h2 { font-family: var(--font-rounded); }
.load-error p { color: var(--ink-soft); }
.draft-banner { align-items: center; margin-bottom: 16px; }
.draft-banner > div { flex: 1; }
.draft-banner strong { display: block; }
.draft-banner p { font-size: 11px; }
.dismiss-draft { display: grid; width: 36px; height: 36px; place-items: center; color: var(--pop-black); border: 0; border-radius: 50%; background: transparent; cursor: pointer; }
.editor-layout { display: grid; grid-template-columns: minmax(0, 1.12fr) minmax(340px, .88fr); align-items: start; gap: 18px; }
.editor-form { display: grid; gap: 18px; padding: clamp(18px, 3.5vw, 34px); }
.basic-grid { display: grid; grid-template-columns: 1.3fr .7fr; gap: 12px; }
.field label { display: flex; justify-content: space-between; }
.field label span { color: var(--ink-soft); font-family: var(--font-body); font-size: 10px; letter-spacing: 0; }
.select:disabled { cursor: not-allowed; opacity: .7; }
.visibility-field { min-width: 0; border: 0; padding: 0; }
.visibility-field legend { margin-bottom: 8px; font-family: var(--font-impact); font-size: 11px; letter-spacing: .07em; text-transform: uppercase; }
.visibility-options { display: grid; grid-template-columns: repeat(3, 1fr); gap: 7px; }
.visibility-options button { display: flex; min-width: 0; min-height: 60px; align-items: center; gap: 8px; color: var(--ink-soft); border: 1.5px solid rgb(16 16 16 / 18%); border-radius: 5px; background: rgb(255 255 255 / 35%); padding: 8px; text-align: left; cursor: pointer; }
.visibility-options button[aria-pressed="true"] { color: var(--ink); border-color: var(--pop-red); background: var(--cloud-pink); box-shadow: inset 4px 0 0 var(--pop-red); }
.visibility-options button > span { display: grid; min-width: 0; flex: 1; }
.visibility-options strong { font-size: 11px; }
.visibility-options small { overflow: hidden; font-size: 9px; text-overflow: ellipsis; white-space: nowrap; }
.sections-stack { display: grid; gap: 10px; }
.no-block-option { display: flex; align-items: center; gap: 7px; margin: -3px 0 2px 17px; color: var(--ink-soft); font-size: 11px; font-weight: 700; cursor: pointer; }
.no-block-option input { width: 16px; height: 16px; accent-color: var(--pop-red); }
.body-total { color: var(--ink-soft); text-align: right; font-family: var(--font-impact); font-size: 10px; }
.body-total.invalid { color: var(--pop-red); }
.section-error { margin-top: -8px; text-align: right; }
.upload-section { border-top: 1.5px dashed rgb(16 16 16 / 18%); padding-top: 18px; }
.upload-section > header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 10px; }
.upload-section h2 { font-family: var(--font-rounded); font-size: 15px; }
.upload-section header p { color: var(--ink-soft); font-size: 10px; }
.upload-section header > span { font-family: var(--font-impact); font-size: 11px; }
.drop-zone { display: flex; width: 100%; min-height: 74px; align-items: center; justify-content: center; gap: 8px; color: var(--ink-soft); border: 2px dashed rgb(16 16 16 / 25%); border-radius: 6px; background: rgb(184 203 232 / 9%); font-size: 12px; font-weight: 800; cursor: pointer; }
.drop-zone.active { border-color: #00877c; background: rgb(0 229 208 / 15%); }
.drop-zone:disabled { cursor: not-allowed; opacity: .5; }
.image-list { display: grid; grid-template-columns: repeat(5, 1fr); gap: 7px; margin-top: 9px; }
.image-list figure { position: relative; overflow: hidden; aspect-ratio: 1; border: 2px solid var(--pop-black); border-radius: 5px; background: var(--cloud-blue); }
.image-list img { width: 100%; height: 100%; object-fit: cover; }
.image-list button { position: absolute; top: 4px; right: 4px; display: grid; width: 28px; height: 28px; place-items: center; color: #fff; border: 1px solid #fff; border-radius: 50%; background: rgb(16 16 16 / 75%); cursor: pointer; }
.uploading-list, .failed-list { display: grid; gap: 5px; margin-top: 8px; }
.uploading-list span, .failed-list div { display: flex; align-items: center; gap: 6px; color: var(--ink-soft); font-size: 10px; }
.uploading-list span > i { width: min(120px, 28vw); height: 5px; overflow: hidden; border-radius: 999px; background: rgb(16 16 16 / 13%); }
.uploading-list span > i b { display: block; height: 100%; border-radius: inherit; background: var(--electric-cyan); transition: width 120ms linear; }
.uploading-list span > em { min-width: 32px; font-family: var(--font-impact); font-style: normal; }
.failed-list div { justify-content: space-between; color: var(--pop-red-dark); }
.failed-list button { display: inline-flex; align-items: center; gap: 3px; color: inherit; border: 0; background: transparent; font-weight: 800; cursor: pointer; }
.editor-actions { display: flex; justify-content: flex-end; gap: 9px; border-top: 1.5px dashed rgb(16 16 16 / 18%); padding-top: 16px; }
.submit-error { align-items: center; justify-content: space-between; }
.submit-error span { flex: 1; }
.submit-error button { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 5px; color: var(--pop-black); border: 2px solid var(--pop-black); border-radius: 4px; background: var(--pop-yellow); padding: 6px 9px; font-size: 10px; font-weight: 900; cursor: pointer; }
.publish-button { min-width: 150px; }
.preview-panel { position: sticky; top: 88px; max-height: calc(100svh - 108px); overflow: auto; }
.preview-panel > header { display: flex; align-items: center; justify-content: space-between; color: var(--cloud); border-bottom: 3px solid var(--pop-black); background: var(--pop-black); padding: 10px 14px; font-family: var(--font-impact); font-size: 10px; }
.preview-panel article { padding: 26px; }
.preview-meta { display: flex; justify-content: space-between; color: var(--ink-soft); font-size: 10px; font-weight: 800; }
.preview-panel h2 { margin: 12px 0 18px; font-family: var(--font-rounded); font-size: 23px; line-height: 1.4; }
.preview-panel article section { border-left: 4px solid var(--cloud-blue); margin-top: 18px; padding-left: 12px; }
.preview-panel article section:nth-of-type(1) { border-color: var(--electric-cyan); }
.preview-panel article section:nth-of-type(2) { border-color: var(--pop-red); }
.preview-panel article section:nth-of-type(4) { border-color: var(--pop-yellow); }
.preview-panel article section > strong { display: block; margin-bottom: 6px; font-family: var(--font-rounded); font-size: 12px; }
.preview-panel article section > p { color: var(--ink-soft); font-size: 12px; }
.mobile-mode { display: none; }
@media (max-width: 940px) {
  .editor-layout { grid-template-columns: 1fr; }
  .mobile-mode { display: grid; grid-template-columns: 1fr 1fr; gap: 3px; margin-bottom: 10px; border: 1px solid var(--glass-stroke); border-radius: 6px; padding: 3px; }
  .mobile-mode button { display: flex; min-height: 38px; align-items: center; justify-content: center; gap: 6px; color: var(--mist); border: 0; border-radius: 4px; background: transparent; font-weight: 800; cursor: pointer; }
  .mobile-mode button[aria-pressed="true"] { color: var(--pop-black); background: var(--pop-yellow); }
  .preview-panel { position: static; max-height: none; }
  .mobile-hidden { display: none; }
}
@media (max-width: 600px) {
  .editor-page { width: min(100% - 24px, 1320px); }
  .editor-heading { align-items: flex-start; flex-direction: column; }
  .basic-grid, .visibility-options { grid-template-columns: 1fr; }
  .visibility-options button { min-height: 52px; }
  .draft-banner { flex-wrap: wrap; }
  .draft-banner .btn { flex: 1; }
  .image-list { grid-template-columns: repeat(3, 1fr); }
  .editor-actions { display: grid; grid-template-columns: 1fr 1fr; }
  .publish-button { min-width: 0; }
}
</style>
