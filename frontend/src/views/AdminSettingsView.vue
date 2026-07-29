<script setup lang="ts">
import { BellRing, MessageCircle, RefreshCw, Save, Settings2, ShieldCheck } from 'lucide-vue-next'
import { onMounted, reactive, ref, watch } from 'vue'
import { adminApi, ApiError } from '@/api'
import AdminTabs from '@/components/AdminTabs.vue'
import CloudLoader from '@/components/CloudLoader.vue'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
const loading = ref(true)
const saving = ref(false)
const error = ref('')
const dirty = ref(false)
const hydrated = ref(false)
const form = reactive({
  anonymousCommentsEnabled: false,
  reportReminderEnabled: true,
  reminderDay: 'SUN',
  reminderClock: '20:00',
})

const weekdays = [
  { value: 'MON', label: '周一' }, { value: 'TUE', label: '周二' },
  { value: 'WED', label: '周三' }, { value: 'THU', label: '周四' },
  { value: 'FRI', label: '周五' }, { value: 'SAT', label: '周六' },
  { value: 'SUN', label: '周日' },
]

watch(form, () => { if (hydrated.value) dirty.value = true }, { deep: true })

function message(reason: unknown, fallback: string) {
  return reason instanceof ApiError ? reason.message : fallback
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const settings = await adminApi.getSettings()
    hydrated.value = false
    form.anonymousCommentsEnabled = settings.anonymousCommentsEnabled
    form.reportReminderEnabled = settings.reportReminderEnabled
    const [day = 'SUN', clock = '20:00'] = settings.reportReminderTime.split(' ')
    form.reminderDay = day
    form.reminderClock = clock
    requestAnimationFrame(() => { dirty.value = false; hydrated.value = true })
  } catch (reason) {
    error.value = message(reason, '系统设置加载失败，请稍后重试')
  } finally { loading.value = false }
}

async function save() {
  if (!dirty.value || saving.value) return
  const reminderTime = `${form.reminderDay} ${form.reminderClock}`
  if (!/^(MON|TUE|WED|THU|FRI|SAT|SUN) ([01][0-9]|2[0-3]):[0-5][0-9]$/.test(reminderTime)) {
    ui.toast('请选择有效的提醒时间', 'error')
    return
  }
  saving.value = true
  try {
    const updated = await adminApi.updateSettings({
      anonymousCommentsEnabled: form.anonymousCommentsEnabled,
      reportReminderEnabled: form.reportReminderEnabled,
      reportReminderTime: reminderTime,
    })
    form.anonymousCommentsEnabled = updated.anonymousCommentsEnabled
    form.reportReminderEnabled = updated.reportReminderEnabled
    const [day, clock] = updated.reportReminderTime.split(' ')
    if (day) form.reminderDay = day
    if (clock) form.reminderClock = clock
    dirty.value = false
    ui.toast('系统设置已保存', 'success')
  } catch (reason) {
    ui.toast(message(reason, '系统设置保存失败'), 'error')
  } finally { saving.value = false }
}

onMounted(load)
</script>

<template>
  <div class="page settings-page">
    <header class="page-heading">
      <div><p class="eyebrow">System controls</p><h1 class="page-title">系统设置</h1><p class="subtitle">控制全院评论身份与周报截止提醒。</p></div>
      <span class="admin-badge"><ShieldCheck :size="17" /> 主席团权限</span>
    </header>
    <AdminTabs />

    <CloudLoader v-if="loading" />
    <section v-else-if="error" class="settings-error paper-panel"><Settings2 :size="30" /><h2>系统设置没有加载出来</h2><p>{{ error }}</p><button class="btn btn-primary" type="button" @click="load"><RefreshCw :size="17" /> 重试</button></section>
    <form v-else class="settings-panel paper-panel" @submit.prevent="save">
      <section class="setting-row">
        <span class="setting-icon cyan"><MessageCircle :size="21" /></span>
        <div><h2>匿名评论</h2><p>开启后，成员可在发表评论时主动选择匿名；后台仍保留治理所需身份。</p></div>
        <label class="switch"><input v-model="form.anonymousCommentsEnabled" type="checkbox" /><span aria-hidden="true" /><strong>{{ form.anonymousCommentsEnabled ? '已开启' : '已关闭' }}</strong></label>
      </section>
      <section class="setting-row reminder-row">
        <span class="setting-icon yellow"><BellRing :size="21" /></span>
        <div><h2>周报提醒</h2><p>在设定时间向本周尚未提交公开或部门周报的成员发送通知。</p></div>
        <label class="switch"><input v-model="form.reportReminderEnabled" type="checkbox" /><span aria-hidden="true" /><strong>{{ form.reportReminderEnabled ? '已开启' : '已关闭' }}</strong></label>
        <fieldset :disabled="!form.reportReminderEnabled">
          <legend>提醒时间</legend>
          <select v-model="form.reminderDay" class="select" aria-label="提醒星期"><option v-for="day in weekdays" :key="day.value" :value="day.value">{{ day.label }}</option></select>
          <input v-model="form.reminderClock" class="input" type="time" aria-label="提醒时刻" />
        </fieldset>
      </section>
      <footer><span :class="{ changed: dirty }">{{ dirty ? '有尚未保存的设置' : '设置已与服务端同步' }}</span><button class="btn btn-primary" type="submit" :disabled="!dirty || saving"><Save :size="17" /> {{ saving ? '保存中…' : '保存设置' }}</button></footer>
    </form>
  </div>
</template>

<style scoped>
.settings-page { width: min(100% - 32px, 960px); }
.subtitle { margin-top: 6px; color: var(--mist); font-size: 12px; }
.admin-badge { display: inline-flex; align-items: center; gap: 6px; color: var(--pop-black); border: 2px solid var(--pop-black); border-radius: 4px; background: var(--pop-yellow); padding: 7px 10px; font-size: 11px; font-weight: 900; box-shadow: 3px 4px 0 var(--pop-black); }
.settings-panel { overflow: hidden; }
.setting-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 14px; border-bottom: 1.5px dashed rgb(16 16 16 / 16%); padding: 24px; }
.setting-row h2 { font-family: var(--font-rounded); font-size: 17px; }
.setting-row p { max-width: 540px; margin-top: 4px; color: var(--ink-soft); font-size: 11px; }
.setting-icon { display: grid; width: 44px; height: 44px; place-items: center; border: 2px solid var(--pop-black); border-radius: 50%; box-shadow: 2px 3px 0 var(--pop-black); }
.setting-icon.cyan { background: var(--electric-cyan); }
.setting-icon.yellow { background: var(--cloud-yellow); }
.switch { display: grid; grid-template-columns: auto auto; align-items: center; gap: 3px 8px; cursor: pointer; }
.switch input { position: absolute; opacity: 0; pointer-events: none; }
.switch > span { position: relative; width: 45px; height: 25px; border: 2px solid var(--pop-black); border-radius: 999px; background: rgb(16 16 16 / 12%); transition: background 180ms; }
.switch > span::after { position: absolute; top: 3px; left: 3px; width: 15px; height: 15px; content: ""; border-radius: 50%; background: var(--pop-black); transition: transform 180ms var(--ease-spring); }
.switch input:checked + span { background: var(--electric-cyan); }
.switch input:checked + span::after { transform: translateX(20px); }
.switch input:focus-visible + span { outline: 3px solid var(--pop-yellow); outline-offset: 3px; }
.switch strong { grid-column: 1 / -1; color: var(--ink-soft); text-align: center; font-size: 9px; }
.reminder-row { grid-template-rows: auto auto; }
.reminder-row fieldset { display: grid; grid-column: 2 / -1; grid-template-columns: 1fr 1fr; gap: 8px; border: 0; padding: 3px 0 0; }
.reminder-row legend { margin-bottom: 6px; color: var(--ink-soft); font-size: 10px; font-weight: 800; }
.reminder-row fieldset:disabled { opacity: .45; }
.settings-panel footer { display: flex; align-items: center; justify-content: flex-end; gap: 14px; background: rgb(184 203 232 / 14%); padding: 15px 24px; }
.settings-panel footer span { margin-right: auto; color: var(--ink-soft); font-size: 10px; }
.settings-panel footer span.changed { color: var(--pop-red-dark); font-weight: 800; }
.settings-error { display: grid; min-height: 330px; place-items: center; align-content: center; gap: 9px; padding: 30px; text-align: center; }
.settings-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.settings-error p { color: var(--ink-soft); }
@media (max-width: 620px) {
  .settings-page { width: min(100% - 24px, 960px); }
  .setting-row { grid-template-columns: auto 1fr; align-items: start; padding: 18px; }
  .switch { grid-column: 2; justify-self: start; }
  .reminder-row fieldset { grid-column: 1 / -1; }
  .settings-panel footer { align-items: stretch; flex-direction: column; }
  .settings-panel footer span { margin: 0; }
  .settings-panel footer .btn { width: 100%; }
}
</style>
