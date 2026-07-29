<script setup lang="ts">
import { BarChart3, BookOpen, Eye, Gauge, MessageCircle, RefreshCw, UsersRound } from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'
import { analyticsApi, ApiError, departmentsApi, type Department, type DepartmentDashboard } from '@/api'
import CloudLoader from '@/components/CloudLoader.vue'
import { useSessionStore } from '@/stores/session'
import { isoWeekMonday, isoWeekNumber } from '@/utils/date'

const session = useSessionStore()
const departments = ref<Department[]>([])
const departmentId = ref(session.user?.department.id ?? '')
const weekStart = ref(isoWeekMonday())
const dashboard = ref<DepartmentDashboard | null>(null)
const loading = ref(true)
const error = ref('')

const selectedWeek = computed(() => isoWeekNumber(weekStart.value))
const totalReports = computed(() => dashboard.value
  ? dashboard.value.interactionDistribution.withInteraction + dashboard.value.interactionDistribution.withoutInteraction
  : 0)
const interactionRate = computed(() => totalReports.value
  ? dashboard.value!.interactionDistribution.withInteraction / totalReports.value
  : 0)

async function load() {
  if (!departmentId.value) return
  loading.value = true
  error.value = ''
  try {
    dashboard.value = await analyticsApi.getDepartmentDashboard(departmentId.value, {
      weekYear: selectedWeek.value.year,
      weekNo: selectedWeek.value.week,
    })
  } catch (reason) {
    dashboard.value = null
    error.value = reason instanceof ApiError ? reason.message : '看板加载失败，请稍后重试'
  } finally { loading.value = false }
}

watch([departmentId, weekStart], load)
onMounted(async () => {
  if (session.isAdmin) {
    try { departments.value = await departmentsApi.list() } catch { departments.value = session.user ? [session.user.department] : [] }
  } else if (session.user) departments.value = [session.user.department]
  if (!departmentId.value) departmentId.value = departments.value[0]?.id ?? ''
  await load()
})
</script>

<template>
  <div class="page dashboard-page">
    <header class="page-heading">
      <div><p class="eyebrow">Department pulse</p><h1 class="page-title">部门看板</h1><p class="subtitle">只对本部门部长与主席团开放，不公开个人绩效排名。</p></div>
      <div class="dashboard-filters">
        <select v-if="session.isAdmin" v-model="departmentId" class="select" aria-label="选择部门"><option v-for="department in departments" :key="department.id" :value="department.id">{{ department.name }}</option></select>
        <input v-model="weekStart" class="input" type="date" aria-label="选择周次" />
      </div>
    </header>

    <CloudLoader v-if="loading" />
    <section v-else-if="error" class="dashboard-error paper-panel"><BarChart3 :size="30" /><h2>统计云层暂时不可用</h2><p>{{ error }}</p><button class="btn btn-primary" type="button" @click="load"><RefreshCw :size="17" /> 重试</button></section>
    <template v-else-if="dashboard">
      <section class="stats-grid" aria-label="部门统计概览">
        <article class="stat paper-panel cyan"><UsersRound :size="21" /><span><small>提交人数</small><strong>{{ dashboard.submittedMembers }}<em>/ {{ dashboard.expectedMembers }}</em></strong></span></article>
        <article class="stat paper-panel yellow"><Gauge :size="21" /><span><small>提交率</small><strong>{{ Math.round(dashboard.submissionRate * 100) }}<em>%</em></strong></span></article>
        <article class="stat paper-panel blue"><Eye :size="21" /><span><small>平均阅读</small><strong>{{ dashboard.averageViews.toFixed(1) }}</strong></span></article>
        <article class="stat paper-panel pink"><MessageCircle :size="21" /><span><small>有互动占比</small><strong>{{ Math.round(interactionRate * 100) }}<em>%</em></strong></span></article>
      </section>

      <section class="dashboard-band">
        <div class="submission-panel paper-panel">
          <header><div><p class="eyebrow">Submission</p><h2>{{ dashboard.department.name }}提交进度</h2></div><strong>{{ dashboard.weekYear }} W{{ dashboard.weekNo }}</strong></header>
          <div class="progress-track" role="progressbar" :aria-valuenow="Math.round(dashboard.submissionRate * 100)" aria-valuemin="0" aria-valuemax="100"><span :style="{ width: `${dashboard.submissionRate * 100}%` }" /></div>
          <div class="submission-copy"><span>{{ dashboard.submittedMembers }} 人已提交</span><span>{{ Math.max(0, dashboard.expectedMembers - dashboard.submittedMembers) }} 人待提交</span></div>
          <div class="interaction-split"><div><i class="with" /><span>有互动 {{ dashboard.interactionDistribution.withInteraction }} 篇</span></div><div><i /><span>暂无互动 {{ dashboard.interactionDistribution.withoutInteraction }} 篇</span></div></div>
        </div>

        <div class="method-note glass"><BookOpen :size="25" /><div><strong>数据口径</strong><p>提交率不含仅自己可见的周报；阅读为滚动 24 小时去重人数；互动包含点赞、评论与收藏。</p></div></div>
      </section>

      <section class="top-reports" aria-labelledby="top-heading">
        <header><div><p class="eyebrow">Active reports</p><h2 id="top-heading">本周活跃周报</h2></div><span>仅用于发现可复用经验</span></header>
        <div v-if="dashboard.topReports.length" class="top-list">
          <RouterLink v-for="(item, index) in dashboard.topReports" :key="item.report.id" :to="{ name: 'report-detail', params: { id: item.report.id } }" class="top-item paper-panel">
            <span class="rank">{{ String(index + 1).padStart(2, '0') }}</span>
            <span class="top-copy"><strong>{{ item.report.title }}</strong><small>{{ item.report.author.name }} · {{ item.report.department.name }}</small></span>
            <span class="top-counts"><span><Eye :size="14" />{{ item.report.counts.viewUv }}</span><span><MessageCircle :size="14" />{{ item.report.counts.comments }}</span></span>
          </RouterLink>
        </div>
        <p v-else class="no-data">本周还没有可展示的活跃周报。</p>
      </section>
    </template>
  </div>
</template>

<style scoped>
.dashboard-page { width: min(100% - 32px, 1180px); }
.subtitle { margin-top: 6px; color: var(--mist); font-size: 12px; }
.dashboard-filters { display: flex; gap: 8px; }
.dashboard-filters .input, .dashboard-filters .select { min-width: 160px; color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 18%); }
.dashboard-filters option { background: var(--canvas-deep); }
.stats-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 22px; }
.stat { display: flex; min-height: 112px; align-items: flex-start; gap: 13px; padding: 18px; }
.stat > svg { margin-top: 4px; }
.stat span { display: grid; }
.stat small { color: var(--ink-soft); font-size: 10px; font-weight: 800; }
.stat strong { font-family: var(--font-impact); font-size: 32px; line-height: 1.2; }
.stat em { margin-left: 3px; font-family: var(--font-body); font-size: 12px; font-style: normal; }
.stat.cyan { border-top: 8px solid var(--electric-cyan); }
.stat.yellow { border-top: 8px solid var(--pop-yellow); transform: rotate(.5deg); }
.stat.blue { border-top: 8px solid var(--cloud-blue); }
.stat.pink { border-top: 8px solid var(--cloud-pink); transform: rotate(-.4deg); }
.dashboard-band { display: grid; grid-template-columns: 1.5fr .5fr; gap: 15px; margin-bottom: 28px; }
.submission-panel { padding: 24px; }
.submission-panel > header { display: flex; align-items: flex-start; justify-content: space-between; }
.submission-panel h2, .top-reports h2 { font-family: var(--font-rounded); font-size: 18px; }
.submission-panel header > strong { font-family: var(--font-impact); font-size: 13px; }
.progress-track { height: 17px; overflow: hidden; margin: 25px 0 8px; border: 2px solid var(--pop-black); border-radius: 999px; background: rgb(16 16 16 / 9%); }
.progress-track span { display: block; height: 100%; background: var(--pop-red); transition: width 900ms var(--ease-spring); }
.submission-copy { display: flex; justify-content: space-between; color: var(--ink-soft); font-size: 10px; font-weight: 700; }
.interaction-split { display: flex; gap: 22px; margin-top: 20px; border-top: 1.5px dashed rgb(16 16 16 / 18%); padding-top: 15px; }
.interaction-split > div { display: flex; align-items: center; gap: 7px; color: var(--ink-soft); font-size: 11px; }
.interaction-split i { width: 10px; height: 10px; border: 2px solid var(--pop-black); border-radius: 50%; background: var(--cloud-blue); }
.interaction-split i.with { background: var(--electric-cyan); }
.method-note { display: flex; align-items: flex-start; gap: 10px; border-radius: 7px; padding: 20px; }
.method-note svg { flex: 0 0 auto; color: var(--cloud-yellow); }
.method-note strong { font-size: 12px; }
.method-note p { margin-top: 4px; color: var(--mist); font-size: 10px; }
.top-reports > header { display: flex; align-items: flex-end; justify-content: space-between; margin-bottom: 13px; }
.top-reports > header > span { color: var(--mist); font-size: 10px; }
.top-list { display: grid; gap: 11px; }
.top-item { display: flex; min-height: 82px; align-items: center; gap: 15px; padding: 14px 18px; transition: transform 220ms var(--ease-spring), box-shadow 220ms; }
.top-item:hover { transform: translate(-2px, -3px); box-shadow: 7px 9px 0 var(--pop-black); }
.rank { color: rgb(16 16 16 / 25%); font-family: var(--font-impact); font-size: 27px; }
.top-copy { display: grid; min-width: 0; flex: 1; }
.top-copy strong { overflow: hidden; font-family: var(--font-rounded); font-size: 14px; text-overflow: ellipsis; white-space: nowrap; }
.top-copy small { color: var(--ink-soft); font-size: 10px; }
.top-counts { display: flex; gap: 12px; }
.top-counts span { display: inline-flex; align-items: center; gap: 4px; color: var(--ink-soft); font-family: var(--font-impact); font-size: 11px; }
.no-data { color: var(--mist); padding: 40px; text-align: center; }
.dashboard-error { display: grid; min-height: 340px; place-items: center; align-content: center; gap: 10px; padding: 30px; text-align: center; }
.dashboard-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.dashboard-error p { color: var(--ink-soft); }
@media (max-width: 850px) { .stats-grid { grid-template-columns: repeat(2, 1fr); } .dashboard-band { grid-template-columns: 1fr; } }
@media (max-width: 580px) {
  .dashboard-page { width: min(100% - 24px, 1180px); }
  .dashboard-filters { width: 100%; flex-direction: column; }
  .stats-grid { gap: 9px; }
  .stat { min-height: 94px; padding: 13px; }
  .stat strong { font-size: 26px; }
  .top-counts { flex-direction: column; gap: 2px; }
}
</style>
