<script setup lang="ts">
import { AlarmClock, AtSign, Bell, CheckCheck, Heart, MessageCircle, RefreshCw, Sparkles } from 'lucide-vue-next'
import { useInfiniteQuery } from '@tanstack/vue-query'
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError, notificationsApi, type Notification as NotificationItem } from '@/api'
import CloudLoader from '@/components/CloudLoader.vue'
import EmptyState from '@/components/EmptyState.vue'
import { useUiStore } from '@/stores/ui'
import { relativeTime } from '@/utils/date'

const router = useRouter()
const ui = useUiStore()
const unreadOnly = ref(false)
const readOverrides = ref(new Set<string>())
const busyId = ref('')
const markingAll = ref(false)

const query = useInfiniteQuery({
  queryKey: computed(() => ['notifications', unreadOnly.value]),
  initialPageParam: undefined as string | undefined,
  queryFn: ({ pageParam }) => notificationsApi.list({ unreadOnly: unreadOnly.value, cursor: pageParam, limit: 20 }),
  getNextPageParam: (lastPage) => lastPage.page.hasMore ? lastPage.page.nextCursor ?? undefined : undefined,
})

const notifications = computed(() => query.data.value?.pages.flatMap((page) => page.items) ?? [])
const unreadCount = computed(() => Math.max(0, (query.data.value?.pages[0]?.unreadCount ?? 0)
  - notifications.value.filter((item) => !item.read && readOverrides.value.has(item.id)).length))

const iconByType = {
  REPORT_LIKED: Heart,
  COMMENT_CREATED: MessageCircle,
  MENTIONED: AtSign,
  REPORT_REMINDER: AlarmClock,
  REPORT_FEATURED: Sparkles,
} as const

function isRead(item: NotificationItem) { return item.read || readOverrides.value.has(item.id) }
function reportId(item: NotificationItem) { return typeof item.payload.reportId === 'string' ? item.payload.reportId : undefined }

async function openNotification(item: NotificationItem) {
  if (!isRead(item)) {
    busyId.value = item.id
    readOverrides.value.add(item.id)
    readOverrides.value = new Set(readOverrides.value)
    try { await notificationsApi.markRead(item.id) }
    catch (reason) {
      readOverrides.value.delete(item.id)
      readOverrides.value = new Set(readOverrides.value)
      ui.toast(reason instanceof ApiError ? reason.message : '标记已读失败', 'error')
    } finally { busyId.value = '' }
  }
  const id = reportId(item)
  if (id) await router.push({ name: 'report-detail', params: { id } })
}

async function markAll() {
  if (markingAll.value || !unreadCount.value) return
  markingAll.value = true
  const previous = new Set(readOverrides.value)
  readOverrides.value = new Set([...readOverrides.value, ...notifications.value.map((item) => item.id)])
  try {
    await notificationsApi.markAllRead()
    ui.toast('全部通知已标记为已读', 'success')
  } catch (reason) {
    readOverrides.value = previous
    ui.toast(reason instanceof ApiError ? reason.message : '操作失败', 'error')
  } finally { markingAll.value = false }
}
</script>

<template>
  <div class="page reading-page notifications-page">
    <header class="page-heading">
      <div><p class="eyebrow">Signals from the cloud</p><h1 class="page-title">通知中心</h1><p class="subtitle">点赞会合并，评论、提及与周报提醒会单独到达。</p></div>
      <button class="btn btn-secondary" type="button" :disabled="markingAll || !unreadCount" @click="markAll"><CheckCheck :size="17" /> 全部已读</button>
    </header>
    <div class="notification-filter">
      <button type="button" :aria-pressed="!unreadOnly" @click="unreadOnly = false">全部</button>
      <button type="button" :aria-pressed="unreadOnly" @click="unreadOnly = true">未读 <span>{{ unreadCount }}</span></button>
    </div>

    <CloudLoader v-if="query.isPending.value" />
    <section v-else-if="query.isError.value" class="notification-error paper-panel"><Bell :size="28" /><h2>通知暂时没有连上</h2><p>{{ query.error.value instanceof ApiError ? query.error.value.message : '请检查网络后重试' }}</p><button class="btn btn-primary" type="button" @click="query.refetch()"><RefreshCw :size="17" /> 重试</button></section>
    <EmptyState v-else-if="!notifications.length" title="暂时没有通知" description="当有人点赞、评论、提及你，或周报截止时间临近时，消息会出现在这里。" :icon="Bell" />
    <section v-else class="notification-list paper-panel" aria-label="通知列表">
      <button v-for="item in notifications" :key="item.id" type="button" :class="{ unread: !isRead(item) }" :disabled="busyId === item.id" @click="openNotification(item)">
        <span class="notification-icon"><component :is="iconByType[item.type]" :size="20" :fill="item.type === 'REPORT_LIKED' ? 'currentColor' : 'none'" /></span>
        <span class="notification-copy"><strong>{{ item.title }}</strong><small>{{ relativeTime(item.createdAt) }}</small></span>
        <span v-if="!isRead(item)" class="unread-dot" aria-label="未读" />
      </button>
    </section>
    <div class="more-row"><button v-if="query.hasNextPage.value" class="btn" type="button" :disabled="query.isFetchingNextPage.value" @click="query.fetchNextPage()">{{ query.isFetchingNextPage.value ? '加载中…' : '加载更多通知' }}</button><span v-else-if="notifications.length">没有更多通知了</span></div>
  </div>
</template>

<style scoped>
.subtitle { margin-top: 6px; color: var(--mist); font-size: 12px; }
.notification-filter { display: flex; gap: 3px; width: fit-content; margin-bottom: 16px; border: 1px solid var(--glass-stroke); border-radius: 6px; padding: 3px; }
.notification-filter button { display: flex; min-height: 36px; align-items: center; gap: 6px; color: var(--mist); border: 0; border-radius: 4px; background: transparent; padding: 6px 15px; font-size: 12px; font-weight: 800; cursor: pointer; }
.notification-filter button[aria-pressed="true"] { color: var(--pop-black); background: var(--pop-yellow); }
.notification-filter span { display: grid; min-width: 19px; height: 19px; place-items: center; color: #fff; border-radius: 50%; background: var(--pop-red); font-size: 9px; }
.notification-list { overflow: hidden; }
.notification-list > button { display: flex; width: 100%; min-height: 78px; align-items: center; gap: 13px; color: var(--ink); border: 0; border-bottom: 1.5px dashed rgb(16 16 16 / 13%); background: transparent; padding: 13px 18px; text-align: left; cursor: pointer; transition: background 180ms, transform 180ms; }
.notification-list > button:last-child { border-bottom: 0; }
.notification-list > button:hover { background: rgb(184 203 232 / 15%); }
.notification-list > button.unread { background: rgb(245 198 208 / 15%); }
.notification-icon { display: grid; width: 42px; height: 42px; flex: 0 0 auto; place-items: center; color: var(--pop-red); border: 2px solid var(--pop-black); border-radius: 55% 45% 58% 42%; background: var(--cloud-yellow); box-shadow: 2px 3px 0 var(--pop-black); }
.notification-copy { display: grid; min-width: 0; flex: 1; }
.notification-copy strong { overflow-wrap: anywhere; font-size: 13px; }
.notification-copy small { color: var(--ink-soft); font-size: 10px; }
.unread-dot { width: 9px; height: 9px; flex: 0 0 auto; border-radius: 50%; background: var(--pop-red); }
.notification-error { display: grid; min-height: 320px; place-items: center; align-content: center; gap: 9px; padding: 30px; text-align: center; }
.notification-error h2 { font-family: var(--font-rounded); font-size: 20px; }
.notification-error p { color: var(--ink-soft); }
.more-row { display: grid; min-height: 90px; place-items: center; color: var(--mist); font-size: 11px; }
</style>
