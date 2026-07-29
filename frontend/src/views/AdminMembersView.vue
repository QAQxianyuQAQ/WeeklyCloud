<script setup lang="ts">
import { RefreshCw, RotateCcw, Save, Search, ShieldCheck, UsersRound } from 'lucide-vue-next'
import { useInfiniteQuery } from '@tanstack/vue-query'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  adminApi,
  ApiError,
  departmentsApi,
  type AdminUser,
  type Department,
  type UserRole,
  type UserStatus,
} from '@/api'
import CloudAvatar from '@/components/CloudAvatar.vue'
import CloudLoader from '@/components/CloudLoader.vue'
import EmptyState from '@/components/EmptyState.vue'
import AdminTabs from '@/components/AdminTabs.vue'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'
import { formatDateTime } from '@/utils/date'

interface MemberEdit {
  departmentId: string
  role: UserRole
  status: UserStatus
}

const session = useSessionStore()
const ui = useUiStore()
const departments = ref<Department[]>([])
const departmentError = ref(false)
const searchInput = ref('')
const searchQuery = ref('')
const departmentId = ref('')
const role = ref<UserRole | ''>('')
const status = ref<UserStatus | ''>('')
const edits = reactive<Record<string, MemberEdit>>({})
const overrides = reactive<Record<string, AdminUser>>({})
const busyId = ref('')

const query = useInfiniteQuery({
  queryKey: computed(() => ['admin-users', departmentId.value, role.value, status.value, searchQuery.value]),
  initialPageParam: undefined as string | undefined,
  queryFn: ({ pageParam }) => adminApi.listUsers({
    cursor: pageParam,
    limit: 20,
    departmentId: departmentId.value || undefined,
    role: role.value || undefined,
    status: status.value || undefined,
    q: searchQuery.value || undefined,
  }),
  getNextPageParam: (lastPage) => lastPage.page.hasMore ? lastPage.page.nextCursor ?? undefined : undefined,
})

const users = computed(() => (query.data.value?.pages.flatMap((page) => page.items) ?? [])
  .map((user) => overrides[user.id] ?? user))
const departmentOptions = computed(() => {
  const values = [...departments.value, ...users.value.map((user) => user.department)]
  return Array.from(new Map(values.map((item) => [item.id, item])).values())
})

watch(users, (items) => {
  for (const user of items) {
    if (!edits[user.id]) resetEdit(user)
  }
}, { immediate: true })

function resetEdit(user: AdminUser) {
  edits[user.id] = { departmentId: user.department.id, role: user.role, status: user.status }
}

function hasChanges(user: AdminUser) {
  const edit = edits[user.id]
  return Boolean(edit && (
    edit.departmentId !== user.department.id
    || edit.role !== user.role
    || edit.status !== user.status
  ))
}

function errorMessage(reason: unknown) {
  return reason instanceof ApiError ? reason.message : '成员资料更新失败，请稍后重试'
}

async function saveMember(user: AdminUser) {
  const edit = edits[user.id]
  if (!edit || !hasChanges(user) || busyId.value || user.id === session.user?.id) return
  busyId.value = user.id
  try {
    const updated = await adminApi.updateUser(user.id, {
      departmentId: edit.departmentId,
      role: edit.role,
      status: edit.status,
    })
    overrides[user.id] = updated
    resetEdit(updated)
    ui.toast(`${updated.name} 的成员权限已更新`, 'success')
  } catch (reason) {
    ui.toast(errorMessage(reason), 'error')
  } finally {
    busyId.value = ''
  }
}

function clearFilters() {
  searchInput.value = ''
  searchQuery.value = ''
  departmentId.value = ''
  role.value = ''
  status.value = ''
}

onMounted(async () => {
  try { departments.value = await departmentsApi.list() }
  catch { departmentError.value = true }
})
</script>

<template>
  <div class="page admin-page">
    <header class="page-heading">
      <div>
        <p class="eyebrow">Access governance</p>
        <h1 class="page-title">成员与角色</h1>
        <p class="subtitle">管理成员所属部门、职责角色与账号状态；修改会使该成员现有会话失效。</p>
      </div>
      <span class="admin-badge"><ShieldCheck :size="17" /> 主席团权限</span>
    </header>
    <AdminTabs />

    <form class="admin-filters glass" @submit.prevent="searchQuery = searchInput.trim()">
      <div class="search-field">
        <input v-model="searchInput" class="input" maxlength="50" placeholder="搜索姓名或学号" aria-label="搜索成员" />
        <button type="submit" aria-label="搜索"><Search :size="18" /></button>
      </div>
      <select v-model="departmentId" class="select" aria-label="按部门筛选">
        <option value="">全部部门</option>
        <option v-for="item in departmentOptions" :key="item.id" :value="item.id">{{ item.name }}</option>
      </select>
      <select v-model="role" class="select" aria-label="按角色筛选">
        <option value="">全部角色</option><option value="MEMBER">干事</option><option value="LEADER">部长</option><option value="ADMIN">主席团</option>
      </select>
      <select v-model="status" class="select" aria-label="按状态筛选">
        <option value="">全部状态</option><option value="ACTIVE">正常</option><option value="PENDING">待审核</option><option value="DISABLED">已停用</option>
      </select>
      <button class="btn filter-reset" type="button" @click="clearFilters"><RotateCcw :size="16" /> 重置</button>
    </form>

    <p v-if="departmentError" class="department-note">部门元数据暂时不可用，仍可管理当前列表中的成员。</p>
    <CloudLoader v-if="query.isPending.value" />
    <section v-else-if="query.isError.value" class="members-error paper-panel">
      <UsersRound :size="30" /><h2>成员列表没有加载出来</h2>
      <p>{{ query.error.value instanceof ApiError ? query.error.value.message : '请检查网络后重试' }}</p>
      <button class="btn btn-primary" type="button" @click="query.refetch()"><RefreshCw :size="17" /> 重试</button>
    </section>
    <EmptyState v-else-if="!users.length" title="没有匹配成员" description="调整部门、角色、状态或搜索条件。" :icon="UsersRound" />

    <section v-else class="members-table paper-panel" aria-label="成员管理列表">
      <header class="table-row table-head"><span>成员</span><span>部门</span><span>角色</span><span>状态</span><span>操作</span></header>
      <article v-for="user in users" :key="user.id" class="table-row">
        <div class="member-cell">
          <CloudAvatar :name="user.name" :src="user.avatarUrl" size="sm" />
          <span><strong>{{ user.name }}</strong><small>{{ user.studentNo }} · {{ user.lastLoginAt ? `最近登录 ${formatDateTime(user.lastLoginAt)}` : '尚未登录' }}</small></span>
        </div>
        <label><span>部门</span><select v-if="edits[user.id]" v-model="edits[user.id].departmentId" class="select" :disabled="user.id === session.user?.id || busyId === user.id"><option v-for="item in departmentOptions" :key="item.id" :value="item.id">{{ item.name }}</option></select></label>
        <label><span>角色</span><select v-if="edits[user.id]" v-model="edits[user.id].role" class="select" :disabled="user.id === session.user?.id || busyId === user.id"><option value="MEMBER">干事</option><option value="LEADER">部长</option><option value="ADMIN">主席团</option></select></label>
        <label><span>状态</span><select v-if="edits[user.id]" v-model="edits[user.id].status" class="select" :disabled="user.id === session.user?.id || busyId === user.id"><option value="ACTIVE">正常</option><option value="PENDING">待审核</option><option value="DISABLED">已停用</option></select></label>
        <div class="row-actions">
          <span v-if="user.id === session.user?.id" class="self-note">当前账号</span>
          <template v-else>
            <button class="icon-action" type="button" :disabled="!hasChanges(user) || busyId === user.id" :aria-label="`撤销 ${user.name} 的修改`" @click="resetEdit(user)"><RotateCcw :size="16" /></button>
            <button class="btn btn-primary save-action" type="button" :disabled="!hasChanges(user) || Boolean(busyId)" @click="saveMember(user)"><Save :size="16" /> {{ busyId === user.id ? '保存中' : '保存' }}</button>
          </template>
        </div>
      </article>
    </section>

    <div class="more-row"><button v-if="query.hasNextPage.value" class="btn" type="button" :disabled="query.isFetchingNextPage.value" @click="query.fetchNextPage()">{{ query.isFetchingNextPage.value ? '加载中…' : '加载更多成员' }}</button><span v-else-if="users.length">成员已全部加载</span></div>
  </div>
</template>

<style scoped>
.admin-page { width: min(100% - 32px, 1280px); }
.subtitle { max-width: 620px; margin-top: 6px; color: var(--mist); font-size: 12px; }
.admin-badge { display: inline-flex; align-items: center; gap: 6px; color: var(--pop-black); border: 2px solid var(--pop-black); border-radius: 4px; background: var(--pop-yellow); padding: 7px 10px; font-size: 11px; font-weight: 900; box-shadow: 3px 4px 0 var(--pop-black); }
.admin-filters { display: grid; grid-template-columns: minmax(210px, 1.5fr) repeat(3, minmax(130px, .7fr)) auto; gap: 8px; margin-bottom: 18px; border-radius: 7px; padding: 12px; }
.admin-filters .input, .admin-filters .select { min-height: 40px; color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 20%); }
.admin-filters option { color: var(--cloud); background: var(--canvas-deep); }
.search-field { position: relative; }
.search-field .input { padding-right: 42px; }
.search-field button { position: absolute; inset: 1px 1px 1px auto; display: grid; width: 40px; place-items: center; color: var(--cloud); border: 0; background: transparent; cursor: pointer; }
.filter-reset { min-height: 40px; padding-block: 6px; }
.department-note { margin: -7px 0 12px; color: var(--cloud-yellow); font-size: 11px; }
.members-table { overflow: hidden; }
.table-row { display: grid; grid-template-columns: minmax(210px, 1.25fr) minmax(135px, .8fr) 120px 120px minmax(125px, auto); align-items: center; gap: 10px; border-bottom: 1.5px dashed rgb(16 16 16 / 14%); padding: 12px 15px; }
.table-row:last-child { border-bottom: 0; }
.table-head { min-height: 43px; color: var(--cloud); border-bottom: 3px solid var(--pop-black); background: var(--pop-black); padding-block: 8px; font-size: 10px; font-weight: 900; text-transform: uppercase; }
.member-cell { display: flex; min-width: 0; align-items: center; gap: 9px; }
.member-cell > span { display: grid; min-width: 0; }
.member-cell strong { overflow: hidden; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
.member-cell small { color: var(--ink-soft); font-size: 9px; }
.table-row label > span { display: none; }
.table-row .select { width: 100%; min-height: 37px; padding: 7px 27px 7px 8px; font-size: 11px; }
.row-actions { display: flex; align-items: center; justify-content: flex-end; gap: 6px; }
.icon-action { display: grid; width: 36px; height: 36px; place-items: center; color: var(--ink-soft); border: 1.5px solid rgb(16 16 16 / 22%); border-radius: 4px; background: transparent; cursor: pointer; }
.icon-action:disabled { cursor: not-allowed; opacity: .35; }
.save-action { min-height: 36px; padding: 6px 9px; }
.self-note { color: #00776d; font-size: 10px; font-weight: 900; }
.members-error { display: grid; min-height: 320px; place-items: center; align-content: center; gap: 9px; padding: 30px; text-align: center; }
.members-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.members-error p { color: var(--ink-soft); font-size: 12px; }
.more-row { display: grid; min-height: 85px; place-items: center; color: var(--mist); font-size: 11px; }
@media (max-width: 980px) {
  .admin-filters { grid-template-columns: repeat(2, 1fr); }
  .table-head { display: none; }
  .table-row { grid-template-columns: repeat(2, minmax(0, 1fr)); align-items: end; padding: 17px; }
  .member-cell, .row-actions { grid-column: 1 / -1; }
  .table-row label > span { display: block; margin-bottom: 4px; color: var(--ink-soft); font-size: 9px; font-weight: 800; }
  .row-actions { justify-content: flex-end; }
}
@media (max-width: 580px) {
  .admin-page { width: min(100% - 24px, 1280px); }
  .page-heading { align-items: flex-start; }
  .admin-filters, .table-row { grid-template-columns: 1fr; }
  .member-cell, .row-actions { grid-column: auto; }
  .row-actions .save-action { flex: 1; }
}
</style>
