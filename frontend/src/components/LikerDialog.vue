<script setup lang="ts">
import { Heart, RefreshCw, UsersRound, X } from 'lucide-vue-next'
import { useInfiniteQuery } from '@tanstack/vue-query'
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { ApiError, engagementApi } from '@/api'
import CloudAvatar from './CloudAvatar.vue'
import CloudLoader from './CloudLoader.vue'

const props = defineProps<{ reportId: string }>()
const emit = defineEmits<{ close: [] }>()

const query = useInfiniteQuery({
  queryKey: ['report-likers', props.reportId],
  initialPageParam: undefined as string | undefined,
  queryFn: ({ pageParam }) => engagementApi.listLikers(props.reportId, { cursor: pageParam, limit: 20 }),
  getNextPageParam: (lastPage) => lastPage.page.hasMore ? lastPage.page.nextCursor ?? undefined : undefined,
})
const users = computed(() => query.data.value?.pages.flatMap((page) => page.items) ?? [])

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') emit('close')
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeydown))
</script>

<template>
  <div class="liker-backdrop" role="presentation" @mousedown.self="$emit('close')">
    <section class="liker-dialog paper-panel" role="dialog" aria-modal="true" aria-labelledby="liker-title">
      <header><span><Heart :size="20" fill="currentColor" /><strong id="liker-title">点赞成员</strong></span><button type="button" aria-label="关闭点赞成员列表" autofocus @click="$emit('close')"><X :size="18" /></button></header>
      <CloudLoader v-if="query.isPending.value" compact paper label="正在读取点赞成员" />
      <div v-else-if="query.isError.value" class="liker-error"><UsersRound :size="27" /><p>{{ query.error.value instanceof ApiError ? query.error.value.message : '点赞成员列表暂时不可用' }}</p><small>名单仅对周报作者、同部门成员与主席团开放。</small><button class="btn" type="button" @click="query.refetch()"><RefreshCw :size="15" /> 重试</button></div>
      <p v-else-if="!users.length" class="liker-empty">还没有成员点赞这份周报。</p>
      <ul v-else>
        <li v-for="user in users" :key="user.id"><CloudAvatar :name="user.name" :src="user.avatarUrl" size="sm" /><span><strong>{{ user.name }}</strong><small>{{ user.department.name }} · {{ user.role === 'ADMIN' ? '主席团' : user.role === 'LEADER' ? '部长' : '干事' }}</small></span></li>
      </ul>
      <button v-if="query.hasNextPage.value" class="btn load-more" type="button" :disabled="query.isFetchingNextPage.value" @click="query.fetchNextPage()">{{ query.isFetchingNextPage.value ? '加载中…' : '加载更多' }}</button>
    </section>
  </div>
</template>

<style scoped>
.liker-backdrop { position: fixed; inset: 0; z-index: 1000; display: grid; place-items: center; background: rgb(16 16 16 / 62%); padding: 16px; backdrop-filter: blur(5px); }
.liker-dialog { width: min(100%, 430px); max-height: min(680px, calc(100svh - 32px)); overflow: auto; }
.liker-dialog > header { position: sticky; top: 0; z-index: 1; display: flex; align-items: center; justify-content: space-between; color: var(--cloud); border-bottom: 3px solid var(--pop-black); background: var(--pop-black); padding: 13px 15px; }
.liker-dialog > header > span { display: flex; align-items: center; gap: 8px; color: var(--cloud-pink); }
.liker-dialog > header strong { color: var(--cloud); font-family: var(--font-rounded); font-size: 15px; }
.liker-dialog > header button { display: grid; width: 34px; height: 34px; place-items: center; color: var(--cloud); border: 0; border-radius: 50%; background: rgb(255 255 255 / 10%); cursor: pointer; }
.liker-dialog ul { list-style: none; }
.liker-dialog li { display: flex; align-items: center; gap: 10px; border-bottom: 1.5px dashed rgb(16 16 16 / 14%); padding: 12px 16px; }
.liker-dialog li > span { display: grid; }
.liker-dialog li strong { font-size: 12px; }
.liker-dialog li small { color: var(--ink-soft); font-size: 9px; }
.liker-error, .liker-empty { display: grid; min-height: 210px; place-items: center; align-content: center; gap: 7px; padding: 25px; color: var(--ink-soft); text-align: center; font-size: 11px; }
.liker-error small { max-width: 280px; font-size: 9px; }
.liker-error .btn { margin-top: 5px; }
.load-more { width: calc(100% - 28px); margin: 12px 14px 15px; }
</style>
