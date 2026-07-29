<script setup lang="ts">
import { Check, FolderPlus, Pencil, RefreshCw, Search, Trash2, X } from 'lucide-vue-next'
import { useInfiniteQuery } from '@tanstack/vue-query'
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ApiError,
  engagementApi,
  favoritesApi,
  type FavoriteGroup,
  type FavoriteReport,
  type ReportSummary,
} from '@/api'
import CloudLoader from '@/components/CloudLoader.vue'
import EmptyState from '@/components/EmptyState.vue'
import ReportCard from '@/components/ReportCard.vue'
import { useUiStore } from '@/stores/ui'

interface Overlay { liked?: boolean; likes?: number }

const router = useRouter()
const ui = useUiStore()
const groups = ref<FavoriteGroup[]>([])
const groupsLoading = ref(true)
const groupsError = ref('')
const selectedGroupId = ref('')
const searchInput = ref('')
const searchQuery = ref('')
const newGroupName = ref('')
const creatingGroup = ref(false)
const editingGroupId = ref('')
const editingName = ref('')
const busyGroupId = ref('')
const deleteTarget = ref<FavoriteGroup | null>(null)
const removedIds = ref(new Set<string>())
const overlays = reactive<Record<string, Overlay>>({})
const busyActions = reactive<Record<string, 'like' | 'favorite' | undefined>>({})

const query = useInfiniteQuery({
  queryKey: computed(() => ['favorites', selectedGroupId.value, searchQuery.value]),
  initialPageParam: undefined as string | undefined,
  queryFn: ({ pageParam }) => favoritesApi.list({
    cursor: pageParam,
    limit: 10,
    groupId: selectedGroupId.value || undefined,
    q: searchQuery.value || undefined,
  }),
  getNextPageParam: (lastPage) => lastPage.page.hasMore ? lastPage.page.nextCursor ?? undefined : undefined,
})

const reports = computed<ReportSummary[]>(() => (query.data.value?.pages.flatMap((page) => page.items) ?? [])
  .filter((report) => !removedIds.value.has(report.id))
  .map((report) => {
    const overlay = overlays[report.id]
    return overlay ? {
      ...report,
      counts: { ...report.counts, likes: overlay.likes ?? report.counts.likes },
      viewerState: { ...report.viewerState, liked: overlay.liked ?? report.viewerState.liked },
    } : report
  }))

function message(reason: unknown, fallback: string) { return reason instanceof ApiError ? reason.message : fallback }

async function loadGroups() {
  groupsLoading.value = true
  groupsError.value = ''
  try { groups.value = await favoritesApi.listGroups() }
  catch (reason) { groupsError.value = message(reason, '收藏分组加载失败') }
  finally { groupsLoading.value = false }
}

async function createGroup() {
  const name = newGroupName.value.trim()
  if (!name || creatingGroup.value) return
  creatingGroup.value = true
  try {
    const group = await favoritesApi.createGroup({ name })
    groups.value.push(group)
    newGroupName.value = ''
    selectedGroupId.value = group.id
    ui.toast('收藏分组已创建', 'success')
  } catch (reason) { ui.toast(message(reason, '分组创建失败'), 'error') }
  finally { creatingGroup.value = false }
}

function startRename(group: FavoriteGroup) {
  editingGroupId.value = group.id
  editingName.value = group.name
}

async function renameGroup(group: FavoriteGroup) {
  const name = editingName.value.trim()
  if (!name || busyGroupId.value) return
  busyGroupId.value = group.id
  try {
    const updated = await favoritesApi.updateGroup(group.id, { name })
    const index = groups.value.findIndex((item) => item.id === group.id)
    if (index >= 0) groups.value[index] = updated
    editingGroupId.value = ''
    ui.toast('分组名称已更新', 'success')
  } catch (reason) { ui.toast(message(reason, '重命名失败'), 'error') }
  finally { busyGroupId.value = '' }
}

async function removeGroup() {
  const group = deleteTarget.value
  if (!group || busyGroupId.value) return
  busyGroupId.value = group.id
  try {
    await favoritesApi.deleteGroup(group.id)
    groups.value = groups.value.filter((item) => item.id !== group.id)
    if (selectedGroupId.value === group.id) selectedGroupId.value = ''
    deleteTarget.value = null
    ui.toast('分组已删除，收藏内容仍保留', 'success')
  } catch (reason) { ui.toast(message(reason, '分组删除失败'), 'error') }
  finally { busyGroupId.value = '' }
}

async function toggleLike(report: ReportSummary) {
  if (busyActions[report.id]) return
  const current = reports.value.find((item) => item.id === report.id) ?? report
  const previous = { liked: current.viewerState.liked, likes: current.counts.likes }
  const next = !previous.liked
  busyActions[report.id] = 'like'
  overlays[report.id] = { liked: next, likes: Math.max(0, previous.likes + (next ? 1 : -1)) }
  try {
    const state = next ? await engagementApi.like(report.id) : await engagementApi.unlike(report.id)
    overlays[report.id] = { liked: state.liked, likes: state.likeCount }
  } catch (reason) {
    overlays[report.id] = previous
    ui.toast(message(reason, '点赞失败，已恢复原状态'), 'error')
  } finally { busyActions[report.id] = undefined }
}

async function unfavorite(report: FavoriteReport | ReportSummary) {
  if (busyActions[report.id]) return
  busyActions[report.id] = 'favorite'
  removedIds.value.add(report.id)
  removedIds.value = new Set(removedIds.value)
  try {
    await favoritesApi.unfavorite(report.id)
    void loadGroups()
    ui.toast('已从收藏夹移除', 'success')
  } catch (reason) {
    removedIds.value.delete(report.id)
    removedIds.value = new Set(removedIds.value)
    ui.toast(message(reason, '取消收藏失败，已恢复原状态'), 'error')
  } finally { busyActions[report.id] = undefined }
}

void loadGroups()
</script>

<template>
  <div class="page favorites-page">
    <header class="page-heading">
      <div><p class="eyebrow">Knowledge archive</p><h1 class="page-title">我的收藏夹</h1><p class="subtitle">把值得交接的经验归档到自己的知识目录。</p></div>
      <form class="search-form" @submit.prevent="searchQuery = searchInput.trim()"><input v-model="searchInput" class="input" maxlength="100" placeholder="搜索标题与正文" aria-label="搜索收藏内容" /><button type="submit" aria-label="搜索"><Search :size="18" /></button></form>
    </header>

    <section class="groups-band" aria-labelledby="groups-heading">
      <header><h2 id="groups-heading">收藏分组</h2><form @submit.prevent="createGroup"><input v-model="newGroupName" class="input" maxlength="30" placeholder="新分组名称" aria-label="新收藏分组名称" /><button class="btn btn-cyan btn-icon" type="submit" :disabled="creatingGroup || !newGroupName.trim()" aria-label="创建分组"><FolderPlus :size="18" /></button></form></header>
      <p v-if="groupsError" class="error-banner">{{ groupsError }} <button type="button" @click="loadGroups"><RefreshCw :size="15" /> 重试</button></p>
      <div class="group-strip">
        <button class="all-group" type="button" :aria-pressed="selectedGroupId === ''" @click="selectedGroupId = ''"><span>全部收藏</span></button>
        <div v-for="group in groups" :key="group.id" class="group-item" :class="{ active: selectedGroupId === group.id }">
          <form v-if="editingGroupId === group.id" @submit.prevent="renameGroup(group)"><input v-model="editingName" class="input" maxlength="30" :aria-label="`重命名 ${group.name}`" /><button type="submit" aria-label="确认重命名"><Check :size="16" /></button><button type="button" aria-label="取消重命名" @click="editingGroupId = ''"><X :size="16" /></button></form>
          <template v-else>
            <button class="group-select" type="button" @click="selectedGroupId = group.id"><span>{{ group.name }}</span><small>{{ group.itemCount }}</small></button>
            <button class="group-tool" type="button" :aria-label="`重命名 ${group.name}`" @click="startRename(group)"><Pencil :size="14" /></button>
            <button class="group-tool danger" type="button" :aria-label="`删除 ${group.name}`" @click="deleteTarget = group"><Trash2 :size="14" /></button>
          </template>
        </div>
        <span v-if="groupsLoading" class="groups-loading">读取中…</span>
      </div>
    </section>

    <CloudLoader v-if="query.isPending.value" />
    <section v-else-if="query.isError.value" class="query-error paper-panel"><h2>收藏内容没有加载出来</h2><p>{{ message(query.error.value, '请检查网络后重试') }}</p><button class="btn btn-primary" type="button" @click="query.refetch()"><RefreshCw :size="17" /> 重试</button></section>
    <EmptyState v-else-if="!reports.length" title="这个收藏夹还是空的" description="在信息流或周报详情中点击收藏，把经验带到这里。" />
    <div v-else class="favorite-grid">
      <ReportCard v-for="(report, index) in reports" :key="report.id" :report="report" :index="index" :busy-action="busyActions[report.id]" @like="toggleLike(report)" @favorite="unfavorite(report)" @comment="router.push({ name: 'report-detail', params: { id: report.id }, hash: '#comments' })" />
    </div>
    <div class="more-row">
      <button v-if="query.hasNextPage.value" class="btn" type="button" :disabled="query.isFetchingNextPage.value" @click="query.fetchNextPage()">{{ query.isFetchingNextPage.value ? '加载中…' : '加载更多' }}</button>
      <span v-else-if="reports.length">收藏内容已全部加载</span>
    </div>

    <div v-if="deleteTarget" class="dialog-backdrop" role="presentation" @mousedown.self="deleteTarget = null">
      <section class="delete-dialog paper-panel" role="dialog" aria-modal="true" aria-labelledby="delete-group-title"><Trash2 :size="25" /><h2 id="delete-group-title">删除“{{ deleteTarget.name }}”？</h2><p>只会删除分组关系，周报仍保留在“全部收藏”中。</p><div><button class="btn" type="button" @click="deleteTarget = null">取消</button><button class="btn btn-primary" type="button" :disabled="Boolean(busyGroupId)" @click="removeGroup">删除分组</button></div></section>
    </div>
  </div>
</template>

<style scoped>
.favorites-page { width: min(100% - 32px, 1260px); }
.subtitle { margin-top: 6px; color: var(--mist); font-size: 12px; }
.search-form { position: relative; width: min(100%, 330px); }
.search-form .input { color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 18%); padding-right: 44px; }
.search-form button { position: absolute; top: 1px; right: 1px; display: grid; width: 42px; height: 42px; place-items: center; color: var(--cloud); border: 0; background: transparent; cursor: pointer; }
.groups-band { margin: 0 0 25px; }
.groups-band > header { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 10px; }
.groups-band h2 { color: var(--cloud); font-family: var(--font-rounded); font-size: 15px; }
.groups-band header form { display: grid; width: min(100%, 270px); grid-template-columns: 1fr auto; gap: 7px; }
.groups-band header .input { min-height: 40px; color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 18%); }
.groups-band .error-banner { align-items: center; margin-bottom: 9px; }
.groups-band .error-banner button { display: inline-flex; align-items: center; gap: 4px; color: #fff; border: 0; background: transparent; font-weight: 800; cursor: pointer; }
.group-strip { display: flex; min-height: 48px; align-items: stretch; gap: 7px; overflow: auto hidden; padding: 2px 2px 8px; scrollbar-width: thin; }
.all-group, .group-item { flex: 0 0 auto; color: var(--cloud); border: 1.5px solid var(--glass-stroke); border-radius: 6px; background: rgb(253 246 236 / 7%); }
.all-group { padding: 8px 15px; font-weight: 800; cursor: pointer; }
.all-group[aria-pressed="true"], .group-item.active { color: #fff; border-color: var(--pop-black); background: var(--pop-red); }
.group-item { display: flex; align-items: center; overflow: hidden; }
.group-select { display: flex; min-height: 43px; align-items: center; gap: 8px; color: inherit; border: 0; background: transparent; padding: 7px 7px 7px 13px; font-size: 12px; font-weight: 800; cursor: pointer; }
.group-select small { display: grid; min-width: 20px; height: 20px; place-items: center; border-radius: 50%; background: rgb(255 255 255 / 13%); font-family: var(--font-impact); font-size: 9px; }
.group-tool { display: grid; width: 32px; height: 35px; place-items: center; color: inherit; border: 0; background: transparent; cursor: pointer; opacity: .65; }
.group-tool:hover { opacity: 1; background: rgb(255 255 255 / 12%); }
.group-tool.danger:hover { color: #fff; background: var(--pop-red-dark); }
.group-item form { display: grid; width: 250px; grid-template-columns: 1fr 34px 34px; gap: 3px; padding: 4px; }
.group-item form .input { min-height: 35px; color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 22%); padding: 7px; }
.group-item form button { display: grid; place-items: center; color: var(--cloud); border: 0; border-radius: 3px; background: rgb(255 255 255 / 10%); cursor: pointer; }
.groups-loading { align-self: center; color: var(--mist); font-size: 11px; }
.favorite-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 300px), 1fr)); gap: clamp(30px, 4vw, 50px); padding: 10px 3px 20px; }
.query-error { display: grid; min-height: 300px; place-items: center; align-content: center; gap: 10px; padding: 30px; text-align: center; }
.query-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.query-error p { color: var(--ink-soft); }
.more-row { display: grid; min-height: 90px; place-items: center; color: var(--mist); font-size: 11px; }
.dialog-backdrop { position: fixed; inset: 0; z-index: 1000; display: grid; place-items: center; background: rgb(16 16 16 / 62%); padding: 16px; backdrop-filter: blur(5px); }
.delete-dialog { display: grid; width: min(100%, 420px); justify-items: start; gap: 9px; padding: 25px; }
.delete-dialog h2 { font-family: var(--font-rounded); font-size: 20px; }
.delete-dialog p { color: var(--ink-soft); font-size: 12px; }
.delete-dialog > div { display: flex; width: 100%; justify-content: flex-end; gap: 8px; margin-top: 7px; }
@media (max-width: 640px) {
  .favorites-page { width: min(100% - 24px, 1260px); }
  .groups-band > header { align-items: stretch; flex-direction: column; }
  .groups-band header form { width: 100%; }
  .search-form { width: 100%; }
}
</style>
