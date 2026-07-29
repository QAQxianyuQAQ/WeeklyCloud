<script setup lang="ts">
import { Bookmark, Camera, Eye, FileText, Heart, MessageCircle, RefreshCw, Save, ShieldCheck } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ApiError, analyticsApi, mediaApi, profileApi, type PersonalAnalytics, type Profile } from '@/api'
import CloudAvatar from '@/components/CloudAvatar.vue'
import CloudLoader from '@/components/CloudLoader.vue'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'
import { formatDate } from '@/utils/date'
import { createUuid } from '@/utils/uuid'

const session = useSessionStore()
const ui = useUiStore()
const profile = ref<Profile | null>(null)
const analytics = ref<PersonalAnalytics | null>(null)
const loading = ref(true)
const error = ref('')
const saving = ref(false)
const avatarBusy = ref(false)
const avatarInput = ref<HTMLInputElement | null>(null)
const pendingAvatarId = ref<string | null>(null)
const pendingAvatarUrl = ref<string | null>(null)
const avatarBound = ref(false)
const form = reactive({ name: '', schoolEmail: '', bio: '' })

const roleLabel = computed(() => ({ MEMBER: '干事', LEADER: '部长', ADMIN: '主席团' })[profile.value?.role ?? 'MEMBER'])
const stats = computed(() => analytics.value ? [
  { label: '写下周报', value: analytics.value.reports, unit: '篇', icon: FileText, tone: 'cyan' },
  { label: '被阅读', value: analytics.value.views, unit: '次', icon: Eye, tone: 'blue' },
  { label: '收到点赞', value: analytics.value.likes, unit: '次', icon: Heart, tone: 'pink' },
  { label: '收到评论', value: analytics.value.comments, unit: '条', icon: MessageCircle, tone: 'yellow' },
  { label: '被收藏', value: analytics.value.favorites, unit: '次', icon: Bookmark, tone: 'red' },
] : [])

function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function semesterRange() {
  const now = new Date()
  const month = now.getMonth()
  const start = month >= 7
    ? new Date(now.getFullYear(), 7, 1)
    : month <= 0
      ? new Date(now.getFullYear() - 1, 7, 1)
      : new Date(now.getFullYear(), 1, 1)
  return { from: localDate(start), to: localDate(now) }
}

function message(reason: unknown, fallback: string) { return reason instanceof ApiError ? reason.message : fallback }

async function load() {
  loading.value = true
  error.value = ''
  analytics.value = null
  const analyticsRequest = analyticsApi.getMyAnalytics(semesterRange()).catch(() => null)
  try {
    const profileData = await profileApi.get()
    profile.value = profileData
    form.name = profileData.name
    form.schoolEmail = profileData.schoolEmail ?? ''
    form.bio = profileData.bio ?? ''
  } catch (reason) {
    error.value = message(reason, '个人资料加载失败')
    loading.value = false
    return
  }
  loading.value = false
  analytics.value = await analyticsRequest
}

async function uploadAvatar(files: FileList | null) {
  const file = files?.[0]
  if (!file || avatarBusy.value) return
  if (!['image/jpeg', 'image/png'].includes(file.type) || file.size > 5 * 1024 * 1024) {
    ui.toast('头像须为 5 MiB 内的 jpg 或 png', 'error')
    return
  }
  avatarBusy.value = true
  try {
    if (pendingAvatarId.value && !avatarBound.value) await mediaApi.remove(pendingAvatarId.value).catch(() => undefined)
    const uploaded = await mediaApi.uploadImage(file, { idempotencyKey: createUuid() })
    pendingAvatarId.value = uploaded.id
    pendingAvatarUrl.value = uploaded.url
    avatarBound.value = false
    ui.toast('头像已上传，保存资料后生效', 'success')
  } catch (reason) { ui.toast(message(reason, '头像上传失败'), 'error') }
  finally {
    avatarBusy.value = false
    if (avatarInput.value) avatarInput.value.value = ''
  }
}

async function save() {
  if (!profile.value || saving.value) return
  if (form.name.trim().length < 2) return ui.toast('姓名至少 2 个字', 'error')
  if (form.bio.length > 200) return ui.toast('个人简介不能超过 200 字', 'error')
  saving.value = true
  try {
    const updated = await profileApi.update({
      name: form.name.trim(),
      schoolEmail: form.schoolEmail.trim() || null,
      bio: form.bio.trim() || null,
      ...(pendingAvatarId.value ? { avatarMediaId: pendingAvatarId.value } : {}),
    })
    profile.value = updated
    avatarBound.value = true
    pendingAvatarUrl.value = null
    if (session.user) session.user = { ...session.user, ...updated }
    ui.toast('个人资料已更新', 'success')
  } catch (reason) { ui.toast(message(reason, '资料保存失败'), 'error') }
  finally { saving.value = false }
}

onMounted(load)
onBeforeUnmount(() => {
  if (pendingAvatarId.value && !avatarBound.value) void mediaApi.remove(pendingAvatarId.value).catch(() => undefined)
})
</script>

<template>
  <div class="page profile-page">
    <header class="page-heading"><div><p class="eyebrow">Personal cloud</p><h1 class="page-title">个人中心</h1><p class="subtitle">管理院科协身份资料，回看这一学期留下的记录。</p></div></header>
    <CloudLoader v-if="loading" />
    <section v-else-if="error" class="profile-error paper-panel"><h2>个人资料没有加载出来</h2><p>{{ error }}</p><button class="btn btn-primary" type="button" @click="load"><RefreshCw :size="17" /> 重试</button></section>
    <template v-else-if="profile">
      <section class="profile-layout">
        <form class="profile-form paper-panel" @submit.prevent="save">
          <div class="identity-header">
            <div class="avatar-editor">
              <CloudAvatar :name="profile.name" :src="pendingAvatarUrl || profile.avatarUrl" size="lg" />
              <input ref="avatarInput" class="sr-only" type="file" accept="image/jpeg,image/png" @change="uploadAvatar(($event.target as HTMLInputElement).files)" />
              <button type="button" :disabled="avatarBusy" :aria-label="avatarBusy ? '头像上传中' : '更换头像'" @click="avatarInput?.click()"><Camera :size="15" /></button>
            </div>
            <div><h2>{{ profile.name }}</h2><p>{{ profile.department.name }} · {{ roleLabel }}</p><span><ShieldCheck :size="13" /> {{ profile.status === 'ACTIVE' ? '账号正常' : profile.status }}</span></div>
          </div>
          <div class="field"><label for="profile-name">姓名</label><input id="profile-name" v-model.trim="form.name" class="input" maxlength="30" autocomplete="name" /></div>
          <div class="field"><label for="profile-student">学号</label><input id="profile-student" :value="profile.studentNo" class="input" disabled /></div>
          <div class="field"><label for="profile-email">学校邮箱</label><input id="profile-email" v-model.trim="form.schoolEmail" class="input" type="email" maxlength="254" autocomplete="email" placeholder="用于找回密码" /></div>
          <div class="field"><label for="profile-bio">个人简介 <span>{{ form.bio.length }}/200</span></label><textarea id="profile-bio" v-model="form.bio" class="textarea" maxlength="200" placeholder="简单介绍你负责的方向" /></div>
          <button class="btn btn-primary save-button" type="submit" :disabled="saving || avatarBusy"><Save :size="17" /> {{ saving ? '保存中…' : '保存资料' }}</button>
        </form>

        <aside class="account-note glass"><ShieldCheck :size="24" /><div><strong>隐私与权限</strong><p>姓名、学号和工作内容只在院科协内部可见。角色与所属部门由主席团管理，无法在个人资料中自行提升。</p></div></aside>
      </section>

      <section v-if="analytics" class="personal-report" aria-labelledby="personal-report-heading">
        <header><div><p class="eyebrow">Semester recap</p><h2 id="personal-report-heading">这学期，你在云上</h2></div><span>{{ formatDate(analytics.from) }} – {{ formatDate(analytics.to) }}</span></header>
        <div class="personal-stats">
          <article v-for="stat in stats" :key="stat.label" class="paper-panel" :class="stat.tone"><component :is="stat.icon" :size="19" /><small>{{ stat.label }}</small><strong>{{ stat.value }}<em>{{ stat.unit }}</em></strong></article>
        </div>
      </section>
    </template>
  </div>
</template>

<style scoped>
.profile-page { width: min(100% - 32px, 1020px); }
.subtitle { margin-top: 6px; color: var(--mist); font-size: 12px; }
.profile-layout { display: grid; grid-template-columns: minmax(0, 2fr) minmax(240px, 1fr); align-items: start; gap: 16px; }
.profile-form { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; padding: clamp(20px, 4vw, 34px); }
.identity-header { display: flex; grid-column: 1 / -1; align-items: center; gap: 15px; border-bottom: 1.5px dashed rgb(16 16 16 / 18%); padding-bottom: 18px; }
.identity-header h2 { font-family: var(--font-rounded); font-size: 20px; }
.identity-header p { color: var(--ink-soft); font-size: 11px; }
.identity-header span { display: inline-flex; align-items: center; gap: 4px; color: #00766d; font-size: 10px; font-weight: 800; }
.avatar-editor { position: relative; }
.avatar-editor button { position: absolute; right: -7px; bottom: -4px; display: grid; width: 31px; height: 31px; place-items: center; color: #fff; border: 2px solid var(--pop-black); border-radius: 50%; background: var(--amber); cursor: pointer; }
.field label { display: flex; justify-content: space-between; }
.field label span { color: var(--ink-soft); font-family: var(--font-body); font-size: 10px; letter-spacing: 0; }
.field:nth-of-type(4) { grid-column: 1 / -1; }
.field .textarea { min-height: 100px; }
.input:disabled { cursor: not-allowed; opacity: .6; }
.save-button { grid-column: 1 / -1; justify-self: end; min-width: 150px; }
.account-note { display: flex; align-items: flex-start; gap: 10px; border-radius: 7px; padding: 20px; }
.account-note svg { flex: 0 0 auto; color: var(--cloud-yellow); }
.account-note strong { font-size: 12px; }
.account-note p { margin-top: 5px; color: var(--mist); font-size: 10px; }
.personal-report { margin-top: 32px; }
.personal-report > header { display: flex; align-items: flex-end; justify-content: space-between; margin-bottom: 13px; }
.personal-report h2 { color: var(--cloud); font-family: var(--font-rounded); font-size: 19px; }
.personal-report header > span { color: var(--mist); font-size: 10px; }
.personal-stats { display: grid; grid-template-columns: repeat(5, 1fr); gap: 10px; }
.personal-stats article { display: grid; min-height: 126px; align-content: start; padding: 15px; }
.personal-stats article.cyan { border-top: 7px solid var(--electric-cyan); }
.personal-stats article.blue { border-top: 7px solid var(--cloud-blue); }
.personal-stats article.pink { border-top: 7px solid var(--cloud-pink); }
.personal-stats article.yellow { border-top: 7px solid var(--pop-yellow); }
.personal-stats article.red { border-top: 7px solid var(--amber); }
.personal-stats small { margin-top: 9px; color: var(--ink-soft); font-size: 9px; font-weight: 800; }
.personal-stats strong { font-family: var(--font-impact); font-size: 27px; }
.personal-stats em { margin-left: 3px; font-family: var(--font-body); font-size: 10px; font-style: normal; }
.profile-error { display: grid; min-height: 320px; place-items: center; align-content: center; gap: 9px; padding: 30px; text-align: center; }
.profile-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.profile-error p { color: var(--ink-soft); }
@media (max-width: 800px) { .profile-layout { grid-template-columns: 1fr; } .personal-stats { grid-template-columns: repeat(3, 1fr); } }
@media (max-width: 560px) {
  .profile-page { width: min(100% - 24px, 1020px); }
  .profile-form { grid-template-columns: 1fr; }
  .field:nth-of-type(4), .save-button { grid-column: auto; }
  .save-button { width: 100%; }
  .personal-stats { grid-template-columns: repeat(2, 1fr); }
  .personal-report > header { align-items: flex-start; flex-direction: column; gap: 5px; }
}
</style>
