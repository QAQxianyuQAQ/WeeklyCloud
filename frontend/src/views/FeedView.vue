<script setup lang="ts">
import { Filter, RefreshCw, Search, SlidersHorizontal, Sparkles } from 'lucide-vue-next'
import { useInfiniteQuery } from '@tanstack/vue-query'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  ApiError,
  departmentsApi,
  engagementApi,
  favoritesApi,
  reportsApi,
  type Department,
  type ReportScope,
  type ReportSort,
  type ReportSummary,
} from '@/api'
import CloudLoader from '@/components/CloudLoader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ReportCard from '@/components/ReportCard.vue'
import StickerField from '@/components/StickerField.vue'
import { isoWeekMonday, isoWeekNumber } from '@/utils/date'
import { useUiStore } from '@/stores/ui'

type WeekFilter = 'ALL' | 'CURRENT' | 'PREVIOUS'
interface ReportOverlay { liked?: boolean; likes?: number; favorited?: boolean; favorites?: number }

const router = useRouter()
const ui = useUiStore()
const departments = ref<Department[]>([])
const filtersOpen = ref(false)
const departmentId = ref('')
const scope = ref<ReportScope>('ALL_VISIBLE')
const sort = ref<ReportSort>('LATEST')
const featuredOnly = ref(false)
const weekFilter = ref<WeekFilter>('ALL')
const tagInput = ref('')
const tag = ref('')
const sentinel = ref<HTMLElement | null>(null)
const overlays = reactive<Record<string, ReportOverlay>>({})
const busyActions = reactive<Record<string, 'like' | 'favorite' | undefined>>({})
let observer: IntersectionObserver | undefined
const gridEl = ref<HTMLElement | null>(null)
const connSvg = ref('')
let resizeObs: ResizeObserver | undefined

function f(n: number) { return n.toFixed(1) }

function drawConns() {
  if (!gridEl.value) { connSvg.value = ''; return }
  const cards = [...gridEl.value.querySelectorAll<HTMLElement>('.report-card')]
  if (cards.length < 2) { connSvg.value = ''; return }
  const wrap = gridEl.value.getBoundingClientRect()
  const W = gridEl.value.clientWidth
  const H = Math.max(gridEl.value.clientHeight, gridEl.value.scrollHeight)
  let paths = ''
  const maxPairs = Math.min(cards.length - 1, 18)
  for (let i = 0; i < maxPairs; i++) {
    const a = cards[i].getBoundingClientRect()
    const b = cards[i + 1].getBoundingClientRect()
    const ax = a.left - wrap.left + a.width * 0.5
    const ay = a.top  - wrap.top  + a.height * 0.75
    const bx = b.left - wrap.left + b.width  * 0.5
    const by = b.top  - wrap.top  + b.height * 0.25
    const dx = bx - ax, dy = by - ay
    const len = Math.hypot(dx, dy)
    if (len < 20 || len > 640) continue
    const nx = -dy / len, ny = dx / len, half = 6.5
    const alpha = (0.18 + (i % 5) * 0.028).toFixed(2)
    if (i % 3 === 2) {
      // rope — quadratic arc, dashed
      const mx = (ax + bx) / 2 + nx * 26
      const my = (ay + by) / 2 + ny * 26
      paths += `<path d="M${f(ax)},${f(ay)} Q${f(mx)},${f(my)} ${f(bx)},${f(by)}"` +
        ` fill="none" stroke="rgba(212,196,180,${alpha})"` +
        ` stroke-width="3.5" stroke-linecap="round" stroke-dasharray="10 8"/>`
    } else {
      // ladder — two parallel rails + rungs every ~28 px
      const lax = ax + nx * half, lay = ay + ny * half
      const lbx = bx + nx * half, lby = by + ny * half
      const rax = ax - nx * half, ray = ay - ny * half
      const rbx = bx - nx * half, rby = by - ny * half
      paths += `<line x1="${f(lax)}" y1="${f(lay)}" x2="${f(lbx)}" y2="${f(lby)}"` +
        ` stroke="rgba(212,196,180,${alpha})" stroke-width="2.6" stroke-linecap="round"/>`
      paths += `<line x1="${f(rax)}" y1="${f(ray)}" x2="${f(rbx)}" y2="${f(rby)}"` +
        ` stroke="rgba(212,196,180,${alpha})" stroke-width="2.6" stroke-linecap="round"/>`
      const steps = Math.max(2, Math.floor(len / 28))
      const ra = (parseFloat(alpha) * 0.65).toFixed(2)
      for (let s = 1; s < steps; s++) {
        const t = s / steps
        const cx = ax + dx * t, cy = ay + dy * t
        paths += `<line x1="${f(cx + nx * half)}" y1="${f(cy + ny * half)}"` +
          ` x2="${f(cx - nx * half)}" y2="${f(cy - ny * half)}"` +
          ` stroke="rgba(212,196,180,${ra})" stroke-width="1.8" stroke-linecap="round"/>`
      }
    }
  }
  connSvg.value = paths
    ? `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" ` +
      `style="position:absolute;top:0;left:0;overflow:visible;pointer-events:none;z-index:0" ` +
      `aria-hidden="true"><g>${paths}</g></svg>`
    : ''
}

const weekParams = computed<{ weekYear?: number; weekNo?: number }>(() => {
  if (weekFilter.value === 'ALL') return {}
  const date = new Date()
  if (weekFilter.value === 'PREVIOUS') date.setDate(date.getDate() - 7)
  const selected = isoWeekNumber(isoWeekMonday(date))
  return { weekYear: selected.year, weekNo: selected.week }
})

const queryKey = computed(() => [
  'reports',
  departmentId.value,
  scope.value,
  sort.value,
  featuredOnly.value,
  weekFilter.value,
  tag.value,
])

const query = useInfiniteQuery({
  queryKey,
  initialPageParam: undefined as string | undefined,
  queryFn: ({ pageParam }) => reportsApi.list({
    cursor: pageParam,
    limit: 10,
    departmentId: departmentId.value || undefined,
    scope: scope.value,
    sort: sort.value,
    featuredOnly: featuredOnly.value || undefined,
    tag: tag.value || undefined,
    weekYear: weekParams.value.weekYear,
    weekNo: weekParams.value.weekNo,
  }),
  getNextPageParam: (lastPage) => lastPage.page.hasMore ? lastPage.page.nextCursor ?? undefined : undefined,
})

const rawReports = computed(() => query.data.value?.pages.flatMap((page) => page.items) ?? [])
const reports = computed<ReportSummary[]>(() => rawReports.value.map((report) => {
  const overlay = overlays[report.id]
  if (!overlay) return report
  return {
    ...report,
    counts: {
      ...report.counts,
      likes: overlay.likes ?? report.counts.likes,
      favorites: overlay.favorites ?? report.counts.favorites,
    },
    viewerState: {
      ...report.viewerState,
      liked: overlay.liked ?? report.viewerState.liked,
      favorited: overlay.favorited ?? report.viewerState.favorited,
    },
  }
}))

function displayedReport(report: ReportSummary) {
  return reports.value.find((item) => item.id === report.id) ?? report
}

function applyTag() { tag.value = tagInput.value.trim() }

function clearFilters() {
  departmentId.value = ''
  scope.value = 'ALL_VISIBLE'
  sort.value = 'LATEST'
  featuredOnly.value = false
  weekFilter.value = 'ALL'
  tagInput.value = ''
  tag.value = ''
}

function actionError(error: unknown) {
  if (error instanceof ApiError) {
    if (error.code === 'RATE_LIMITED') return '操作太快了，请稍后再试'
    return error.message
  }
  return '网络连接失败，已恢复原状态'
}

async function toggleLike(report: ReportSummary) {
  if (busyActions[report.id]) return
  const current = displayedReport(report)
  const previous = { liked: current.viewerState.liked, likes: current.counts.likes }
  const nextLiked = !previous.liked
  busyActions[report.id] = 'like'
  overlays[report.id] = {
    ...overlays[report.id],
    liked: nextLiked,
    likes: Math.max(0, previous.likes + (nextLiked ? 1 : -1)),
  }
  try {
    const state = nextLiked ? await engagementApi.like(report.id) : await engagementApi.unlike(report.id)
    overlays[report.id] = { ...overlays[report.id], liked: state.liked, likes: state.likeCount }
    ui.toast(state.liked ? '已点赞，作者会收到通知' : '已取消点赞', 'success')
  } catch (error) {
    overlays[report.id] = { ...overlays[report.id], ...previous }
    ui.toast(actionError(error), 'error')
  } finally { busyActions[report.id] = undefined }
}

async function toggleFavorite(report: ReportSummary) {
  if (busyActions[report.id]) return
  const current = displayedReport(report)
  const previous = { favorited: current.viewerState.favorited, favorites: current.counts.favorites }
  const nextFavorited = !previous.favorited
  busyActions[report.id] = 'favorite'
  overlays[report.id] = {
    ...overlays[report.id],
    favorited: nextFavorited,
    favorites: Math.max(0, previous.favorites + (nextFavorited ? 1 : -1)),
  }
  try {
    const state = nextFavorited ? await favoritesApi.favorite(report.id) : await favoritesApi.unfavorite(report.id)
    overlays[report.id] = { ...overlays[report.id], favorited: state.favorited, favorites: state.favoriteCount }
    ui.toast(state.favorited ? '已收进收藏夹' : '已从收藏夹移除', 'success')
  } catch (error) {
    overlays[report.id] = { ...overlays[report.id], ...previous }
    ui.toast(actionError(error), 'error')
  } finally { busyActions[report.id] = undefined }
}

// Re-draw when grid element mounts/changes
watch(gridEl, (el) => {
  resizeObs?.disconnect()
  if (!el) return
  resizeObs = new ResizeObserver(() => drawConns())
  resizeObs.observe(el)
  drawConns()
}, { flush: 'post' })

// Re-draw whenever report list updates (new page loaded, filter change, etc.)
watch(reports, async () => { await nextTick(); drawConns() }, { flush: 'post' })

onMounted(async () => {
  try { departments.value = await departmentsApi.list() } catch { /* Feed still works without the department filter. */ }
  observer = new IntersectionObserver((entries) => {
    if (entries[0]?.isIntersecting && query.hasNextPage.value && !query.isFetchingNextPage.value) {
      void query.fetchNextPage()
    }
  }, { rootMargin: '280px' })
  if (sentinel.value) observer.observe(sentinel.value)
})
onBeforeUnmount(() => { observer?.disconnect(); resizeObs?.disconnect() })
</script>

<template>
  <section class="feed-page">
    <StickerField />
    <div class="page feed-content">
      <header class="feed-heading">
        <div>
          <p class="eyebrow">Weekly field notes</p>
          <h1 class="page-title">本周云海 · Feed</h1>
          <p class="feed-subtitle">院科协每一份正在发生的工作与经验。</p>
        </div>
        <div class="heading-actions">
          <RouterLink class="btn btn-primary" :to="{ name: 'report-new' }">写周报</RouterLink>
          <button class="btn btn-ghost filter-toggle" type="button" :aria-expanded="filtersOpen" @click="filtersOpen = !filtersOpen">
            <SlidersHorizontal :size="17" /> 筛选
          </button>
        </div>
      </header>

      <div class="quick-filters" aria-label="信息流范围与排序">
        <div class="chip-row">
          <button class="chip" type="button" :aria-pressed="scope === 'ALL_VISIBLE'" @click="scope = 'ALL_VISIBLE'">全部可见</button>
          <button class="chip" type="button" :aria-pressed="scope === 'MY_REPORTS'" @click="scope = 'MY_REPORTS'">我写的</button>
          <button class="chip" type="button" :aria-pressed="scope === 'MY_FAVORITES'" @click="scope = 'MY_FAVORITES'">我收藏的</button>
          <button class="chip" type="button" :aria-pressed="featuredOnly" @click="featuredOnly = !featuredOnly"><Sparkles :size="14" /> 精华墙</button>
        </div>
        <div class="sort-switch" role="group" aria-label="排序">
          <button type="button" :aria-pressed="sort === 'LATEST'" @click="sort = 'LATEST'">最新</button>
          <button type="button" :aria-pressed="sort === 'HOT'" @click="sort = 'HOT'"><Sparkles :size="14" /> 最热</button>
        </div>
      </div>

      <Transition name="filters">
        <form v-if="filtersOpen" class="filters-panel glass" @submit.prevent="applyTag">
          <div class="field">
            <label for="feed-department">部门</label>
            <select id="feed-department" v-model="departmentId" class="select filter-input">
              <option value="">全部部门</option>
              <option v-for="department in departments" :key="department.id" :value="department.id">{{ department.name }}</option>
            </select>
          </div>
          <div class="field">
            <label for="feed-week">周期</label>
            <select id="feed-week" v-model="weekFilter" class="select filter-input">
              <option value="ALL">全部周期</option>
              <option value="CURRENT">本周</option>
              <option value="PREVIOUS">上周</option>
            </select>
          </div>
          <div class="field tag-filter">
            <label for="feed-tag">标签</label>
            <div>
              <input id="feed-tag" v-model="tagInput" class="input filter-input" maxlength="20" placeholder="输入标签名" />
              <button class="search-button" type="submit" aria-label="按标签筛选"><Search :size="18" /></button>
            </div>
          </div>
          <button class="btn btn-ghost clear-button" type="button" @click="clearFilters"><Filter :size="16" /> 清除</button>
        </form>
      </Transition>

      <CloudLoader v-if="query.isPending.value" />

      <div v-else-if="query.isError.value" class="feed-error paper-panel">
        <span class="error-cloud" aria-hidden="true" />
        <h2>云层暂时没有连上</h2>
        <p>{{ query.error.value instanceof ApiError ? query.error.value.message : '无法获取周报，请检查网络后重试。' }}</p>
        <button class="btn btn-primary" type="button" @click="query.refetch()"><RefreshCw :size="17" /> 重新加载</button>
      </div>

      <EmptyState
        v-else-if="!reports.length"
        title="这片云海还没有周报"
        description="调整筛选条件，或写下本周第一份记录。"
        action-label="清除筛选"
        @action="clearFilters"
      />

      <div v-else ref="gridEl" class="report-grid">
        <div class="conn-layer" v-html="connSvg" />
        <ReportCard
          v-for="(report, index) in reports"
          :key="report.id"
          :report="report"
          :index="index"
          :busy-action="busyActions[report.id]"
          @like="toggleLike(report)"
          @favorite="toggleFavorite(report)"
          @comment="router.push({ name: 'report-detail', params: { id: report.id }, hash: '#comments' })"
        />
      </div>

      <div ref="sentinel" class="load-sentinel" aria-live="polite">
        <CloudLoader v-if="query.isFetchingNextPage.value" compact label="正在接住更多周报" />
        <span v-else-if="reports.length && !query.hasNextPage.value">已经到云海尽头了</span>
      </div>
    </div>
  </section>
</template>

<style scoped>
.feed-page { position: relative; min-height: 70vh; overflow-x: clip; }
.feed-content { position: relative; z-index: 1; width: min(100% - 32px, 1260px); }
.feed-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; margin: 6px 0 22px; }
.feed-subtitle { margin-top: 6px; color: var(--mist); font-size: 13px; }
.heading-actions { display: flex; flex: 0 0 auto; gap: 9px; }
.quick-filters { display: flex; align-items: center; justify-content: space-between; gap: 14px; margin-bottom: 18px; }
.sort-switch { display: flex; flex: 0 0 auto; gap: 3px; border: 1px solid var(--glass-stroke); border-radius: 6px; background: rgb(253 246 236 / 7%); padding: 3px; }
.sort-switch button { display: flex; min-height: 34px; align-items: center; gap: 5px; color: var(--mist); border: 0; border-radius: 4px; background: transparent; padding: 5px 12px; font-size: 12px; font-weight: 800; cursor: pointer; }
.sort-switch button[aria-pressed="true"] { color: var(--pop-black); background: var(--pop-yellow); }
.filters-panel { display: grid; grid-template-columns: 1fr 1fr 1.4fr auto; align-items: end; gap: 12px; margin-bottom: 24px; border-radius: 7px; padding: 15px; }
.filter-input { color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 18%); }
.filter-input:focus { border-color: var(--pop-yellow); background: rgb(0 0 0 / 28%); box-shadow: 0 0 0 4px rgb(255 212 0 / 10%); }
.filter-input option { background: var(--canvas-deep); }
.tag-filter > div { position: relative; }
.tag-filter .input { padding-right: 45px; }
.search-button { position: absolute; top: 1px; right: 1px; display: grid; width: 42px; height: 42px; place-items: center; color: var(--cloud); border: 0; background: transparent; cursor: pointer; }
.clear-button { height: 44px; }
.filters-enter-active, .filters-leave-active { transition: opacity 220ms, transform 220ms var(--ease-spring); }
.filters-enter-from, .filters-leave-to { opacity: 0; transform: translateY(-10px); }
.report-grid {
  position: relative;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 300px), 1fr));
  gap: clamp(32px, 4vw, 54px);
  padding: 12px 3px 20px;
}
/* connection overlay — absolutely positioned, does not occupy a grid cell */
.conn-layer { position: absolute; inset: 0; overflow: visible; pointer-events: none; z-index: 0; }

.report-grid::before {
  position: absolute;
  inset: 6% 3%;
  z-index: -1;
  content: "";
  opacity: .2;
  background: repeating-linear-gradient(118deg, transparent 0 44px, var(--cloud) 45px 47px, transparent 48px 90px);
  mask-image: linear-gradient(to bottom, transparent, #000 12%, #000 88%, transparent);
}
.feed-error { display: grid; min-height: 320px; place-items: center; align-content: center; gap: 10px; padding: 30px; text-align: center; }
.feed-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.feed-error p { color: var(--ink-soft); font-size: 13px; }
.error-cloud { width: 86px; height: 48px; border-radius: 58% 42% 62% 38%; background: var(--canvas-deep); animation: shake 2.4s ease-in-out infinite; }
.load-sentinel { display: grid; min-height: 90px; place-items: center; color: var(--mist); font-size: 11px; }
@media (max-width: 760px) {
  .feed-heading { align-items: flex-start; flex-direction: column; }
  .heading-actions { width: 100%; }
  .heading-actions .btn { flex: 1; }
  .quick-filters { align-items: flex-start; flex-direction: column; }
  .filters-panel { grid-template-columns: 1fr 1fr; }
  .tag-filter { grid-column: 1 / -1; }
}
@media (max-width: 480px) {
  .feed-content { width: min(100% - 24px, 1260px); }
  .filters-panel { grid-template-columns: 1fr; }
  .tag-filter { grid-column: auto; }
  .clear-button { width: 100%; }
  .quick-filters .chip-row { display: grid; width: 100%; grid-template-columns: repeat(2, 1fr); }
  .quick-filters .chip { padding-inline: 7px; }
  .sort-switch { width: 100%; }
  .sort-switch button { flex: 1; justify-content: center; }
}
</style>
