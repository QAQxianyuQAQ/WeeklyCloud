<script setup lang="ts">
import {
  ArrowLeft,
  AtSign,
  Building2,
  CalendarDays,
  Eye,
  FolderOpen,
  Globe2,
  LockKeyhole,
  PenLine,
  Pin,
  RefreshCw,
  Send,
  Sparkles,
  Trash2,
  UsersRound,
  X,
} from 'lucide-vue-next'
import { useQuery } from '@tanstack/vue-query'
import { computed, nextTick, ref, toRaw, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ApiError,
  commentsApi,
  departmentsApi,
  engagementApi,
  favoritesApi,
  reportsApi,
  type Comment,
  type CommentPageData,
  type CommentReply,
  type ReportDetail,
  type UserSummary,
} from '@/api'
import CloudAvatar from '@/components/CloudAvatar.vue'
import CloudLoader from '@/components/CloudLoader.vue'
import CommentThread from '@/components/CommentThread.vue'
import EngagementButton from '@/components/EngagementButton.vue'
import FavoriteGroupPicker from '@/components/FavoriteGroupPicker.vue'
import MarkdownContent from '@/components/MarkdownContent.vue'
import LikerDialog from '@/components/LikerDialog.vue'
import { useReportViewTracker } from '@/composables/useReportViewTracker'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'
import { formatDateTime } from '@/utils/date'
import { createUuid } from '@/utils/uuid'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const ui = useUiStore()
const reportId = computed(() => String(route.params.id ?? ''))
const reportBody = ref<HTMLElement | null>(null)
const report = ref<ReportDetail | null>(null)
const comments = ref<Comment[]>([])
const commentPage = ref<CommentPageData['page']>({ hasMore: false })
const anonymousEnabled = ref(false)
const commentText = ref('')
const commentLength = computed(() => Array.from(commentText.value).length)
const anonymous = ref(false)
const replyTo = ref<Comment | null>(null)
const commentBusy = ref(false)
const commentsMoreBusy = ref(false)
const deletingCommentId = ref('')
const likeBusy = ref(false)
const favoriteBusy = ref(false)
const manageBusy = ref(false)
const deleteConfirmOpen = ref(false)
const groupPickerOpen = ref(false)
const likerListOpen = ref(false)
const mentionOpen = ref(false)
const memberSearch = ref('')
const memberResults = ref<UserSummary[]>([])
const selectedMentions = ref<UserSummary[]>([])
const mentionBusy = ref(false)
let mentionTimer: number | undefined
let mentionGeneration = 0

const reportQuery = useQuery({
  queryKey: computed(() => ['report', reportId.value]),
  queryFn: () => reportsApi.get(reportId.value),
})

const canLoadComments = computed(() => Boolean(report.value?.viewerState.canInteract))
const commentsQuery = useQuery({
  queryKey: computed(() => ['comments', reportId.value]),
  queryFn: () => commentsApi.list(reportId.value, { limit: 20 }),
  enabled: canLoadComments,
})

const viewTrackingEnabled = computed(() => Boolean(
  report.value && session.user && report.value.author.id !== session.user.id,
))

const visibility = computed(() => ({
  ALL: { label: '全院科协可见', icon: Globe2 },
  DEPARTMENT: { label: '仅本部门可见', icon: Building2 },
  PRIVATE: { label: '仅自己可见', icon: LockKeyhole },
})[report.value?.visibility ?? 'ALL'])

const roleName = computed(() => ({ MEMBER: '干事', LEADER: '部长', ADMIN: '主席团' })[report.value?.author.role ?? 'MEMBER'])

watch(reportQuery.data, (value) => {
  if (!value) return
  report.value = structuredClone(toRaw(value))
  document.title = `${value.title} · 云上周报`
}, { immediate: true })

watch(commentsQuery.data, (value) => {
  if (!value) return
  comments.value = structuredClone(toRaw(value).items)
  commentPage.value = value.page
  anonymousEnabled.value = value.anonymousCommentsEnabled
  if (route.hash === '#comments') nextTick(() => document.querySelector('#comments')?.scrollIntoView())
}, { immediate: true })

watch(memberSearch, () => {
  window.clearTimeout(mentionTimer)
  if (!memberSearch.value.trim()) {
    memberResults.value = []
    return
  }
  mentionTimer = window.setTimeout(searchMembers, 260)
})

async function trackView(trigger: 'DWELL_3S' | 'SCROLL_HALF') {
  if (!report.value) return
  try {
    const receipt = await reportsApi.recordView(report.value.id, { trigger })
    if (report.value) report.value.counts.viewUv = receipt.currentViewUv
  } catch {
    // Reading remains uninterrupted if telemetry cannot be recorded.
  }
}

useReportViewTracker(reportBody, viewTrackingEnabled, trackView)

function errorMessage(reason: unknown, fallback: string) {
  if (reason instanceof ApiError) {
    if (reason.code === 'RATE_LIMITED') return '操作过于频繁，请稍后再试'
    if (reason.code === 'DUPLICATE_COMMENT') return '请勿重复提交相同评论'
    return reason.message
  }
  return fallback
}

async function toggleLike() {
  if (!report.value || likeBusy.value) return
  const previous = { liked: report.value.viewerState.liked, count: report.value.counts.likes }
  const next = !previous.liked
  likeBusy.value = true
  report.value.viewerState.liked = next
  report.value.counts.likes = Math.max(0, previous.count + (next ? 1 : -1))
  try {
    const state = next ? await engagementApi.like(report.value.id) : await engagementApi.unlike(report.value.id)
    if (report.value) {
      report.value.viewerState.liked = state.liked
      report.value.counts.likes = state.likeCount
    }
    ui.toast(state.liked ? '已点赞，作者会收到通知' : '已取消点赞', 'success')
  } catch (reason) {
    if (report.value) {
      report.value.viewerState.liked = previous.liked
      report.value.counts.likes = previous.count
    }
    ui.toast(errorMessage(reason, '点赞失败，已恢复原状态'), 'error')
  } finally { likeBusy.value = false }
}

async function toggleFavorite() {
  if (!report.value || favoriteBusy.value) return
  const previous = { favorited: report.value.viewerState.favorited, count: report.value.counts.favorites }
  const next = !previous.favorited
  favoriteBusy.value = true
  report.value.viewerState.favorited = next
  report.value.counts.favorites = Math.max(0, previous.count + (next ? 1 : -1))
  try {
    const state = next ? await favoritesApi.favorite(report.value.id) : await favoritesApi.unfavorite(report.value.id)
    if (report.value) {
      report.value.viewerState.favorited = state.favorited
      report.value.viewerState.favoriteGroupIds = state.groupIds
      report.value.counts.favorites = state.favoriteCount
    }
    ui.toast(state.favorited ? '已收藏，可继续归档到分组' : '已取消收藏', 'success')
    if (state.favorited) groupPickerOpen.value = true
  } catch (reason) {
    if (report.value) {
      report.value.viewerState.favorited = previous.favorited
      report.value.counts.favorites = previous.count
    }
    ui.toast(errorMessage(reason, '收藏失败，已恢复原状态'), 'error')
  } finally { favoriteBusy.value = false }
}

function setGroupIds(ids: string[]) {
  if (report.value) report.value.viewerState.favoriteGroupIds = ids
}

async function searchMembers() {
  const query = memberSearch.value.trim()
  if (!query) return
  const generation = ++mentionGeneration
  mentionBusy.value = true
  try {
    const result = await departmentsApi.listMembers({ q: query, limit: 8 })
    if (generation === mentionGeneration) {
      const selectedIds = new Set(selectedMentions.value.map((member) => member.id))
      memberResults.value = result.items.filter((member) => !selectedIds.has(member.id))
    }
  } catch (reason) {
    if (generation === mentionGeneration) ui.toast(errorMessage(reason, '成员搜索失败'), 'error')
  } finally { if (generation === mentionGeneration) mentionBusy.value = false }
}

function addMention(member: UserSummary) {
  selectedMentions.value.push(member)
  if (!commentText.value.includes(`@${member.name}`)) commentText.value += `${commentText.value ? ' ' : ''}@${member.name} `
  memberSearch.value = ''
  mentionOpen.value = false
}

function removeMention(id: string) {
  selectedMentions.value = selectedMentions.value.filter((member) => member.id !== id)
}

function startReply(comment: Comment) {
  replyTo.value = comment
  nextTick(() => document.querySelector<HTMLTextAreaElement>('#comment-input')?.focus())
}

function focusComment() {
  document.querySelector<HTMLTextAreaElement>('#comment-input')?.focus()
}

function cancelReply() { replyTo.value = null }

function asReply(created: Comment, parentId: string): CommentReply {
  return {
    id: created.id,
    reportId: created.reportId,
    parentId,
    author: created.author,
    content: created.content,
    anonymous: created.anonymous,
    authorReply: created.authorReply,
    deleted: created.deleted,
    canDelete: created.canDelete,
    createdAt: created.createdAt,
  }
}

async function submitComment() {
  if (!report.value || commentBusy.value) return
  const content = commentText.value.trim()
  if (!content) return ui.toast('评论不能为空', 'error')
  if (Array.from(content).length > 500) return ui.toast('评论不能超过 500 字', 'error')
  commentBusy.value = true
  try {
    const created = await commentsApi.create(report.value.id, {
      parentId: replyTo.value?.id ?? null,
      content,
      mentionedUserIds: selectedMentions.value.map((member) => member.id),
      anonymous: anonymous.value,
    }, { idempotencyKey: createUuid() })
    if (replyTo.value) {
      const parent = comments.value.find((comment) => comment.id === replyTo.value?.id)
      if (parent) parent.replies.push(asReply(created, parent.id))
    } else {
      comments.value.push(created)
    }
    report.value.counts.comments += 1
    commentText.value = ''
    selectedMentions.value = []
    anonymous.value = false
    replyTo.value = null
    ui.toast('评论已发布', 'success')
  } catch (reason) {
    ui.toast(errorMessage(reason, '评论发布失败'), 'error')
  } finally { commentBusy.value = false }
}

async function loadMoreComments() {
  if (!commentPage.value.hasMore || !commentPage.value.nextCursor || commentsMoreBusy.value) return
  commentsMoreBusy.value = true
  try {
    const next = await commentsApi.list(reportId.value, { cursor: commentPage.value.nextCursor, limit: 20 })
    comments.value.push(...next.items)
    commentPage.value = next.page
  } catch (reason) { ui.toast(errorMessage(reason, '更多评论加载失败'), 'error') }
  finally { commentsMoreBusy.value = false }
}

async function deleteComment(id: string) {
  if (deletingCommentId.value) return
  deletingCommentId.value = id
  try {
    await commentsApi.remove(id)
    let deleted = false
    for (const root of comments.value) {
      if (root.id === id && !root.deleted) {
        Object.assign(root, { content: '评论已删除', deleted: true, author: null, canDelete: false })
        deleted = true
      }
      const reply = root.replies.find((item) => item.id === id)
      if (reply && !reply.deleted) {
        Object.assign(reply, { content: '评论已删除', deleted: true, author: null, canDelete: false })
        deleted = true
      }
    }
    if (deleted && report.value) report.value.counts.comments = Math.max(0, report.value.counts.comments - 1)
    ui.toast('评论已删除', 'success')
  } catch (reason) { ui.toast(errorMessage(reason, '评论删除失败'), 'error') }
  finally { deletingCommentId.value = '' }
}

async function togglePin() {
  if (!report.value || manageBusy.value) return
  manageBusy.value = true
  try {
    report.value = report.value.pinned ? await reportsApi.unpin(report.value.id) : await reportsApi.pin(report.value.id)
    ui.toast(report.value.pinned ? '周报已置顶' : '已取消置顶', 'success')
  } catch (reason) { ui.toast(errorMessage(reason, '置顶操作失败'), 'error') }
  finally { manageBusy.value = false }
}

async function toggleFeature() {
  if (!report.value || manageBusy.value) return
  manageBusy.value = true
  try {
    report.value = report.value.featured ? await reportsApi.unfeature(report.value.id) : await reportsApi.feature(report.value.id)
    ui.toast(report.value.featured ? '已确认为精华周报' : '已取消精华', 'success')
  } catch (reason) { ui.toast(errorMessage(reason, '加精操作失败'), 'error') }
  finally { manageBusy.value = false }
}

async function removeReport() {
  if (!report.value || manageBusy.value) return
  manageBusy.value = true
  try {
    await reportsApi.remove(report.value.id)
    ui.toast('周报已删除，将按规则保留 30 天', 'success')
    await router.replace({ name: 'feed' })
  } catch (reason) { ui.toast(errorMessage(reason, '周报删除失败'), 'error') }
  finally { manageBusy.value = false; deleteConfirmOpen.value = false }
}
</script>

<template>
  <div class="page reading-page detail-page">
    <button class="back-button" type="button" @click="router.back()"><ArrowLeft :size="17" /> 返回</button>

    <CloudLoader v-if="reportQuery.isPending.value" />

    <section v-else-if="reportQuery.isError.value" class="detail-error paper-panel">
      <span class="dark-cloud" aria-hidden="true" />
      <h1>{{ reportQuery.error.value instanceof ApiError && reportQuery.error.value.status === 404 ? '没有找到这份周报' : '周报暂时无法打开' }}</h1>
      <p>资源不存在、已删除或当前账号没有查看权限时，都会显示这个页面。</p>
      <div><button class="btn btn-primary" type="button" @click="reportQuery.refetch()"><RefreshCw :size="17" /> 重试</button><RouterLink class="btn" :to="{ name: 'feed' }">返回信息流</RouterLink></div>
    </section>

    <article v-else-if="report" class="report-paper paper-panel">
      <header class="report-header">
        <div class="meta-row">
          <span class="department-chip">{{ report.department.name }}</span>
          <span><CalendarDays :size="14" /> {{ report.weekYear }} W{{ String(report.weekNo).padStart(2, '0') }}</span>
          <span><component :is="visibility.icon" :size="14" /> {{ visibility.label }}</span>
          <span v-if="report.pinned" class="special"><Pin :size="13" /> 置顶</span>
          <span v-if="report.featured" class="special feature"><Sparkles :size="13" /> 精华</span>
        </div>
        <h1>{{ report.title }}</h1>
        <div class="author-bar">
          <CloudAvatar :name="report.author.name" :src="report.author.avatarUrl" size="md" />
          <span><strong>{{ report.author.name }}</strong><small>{{ report.department.name }} · {{ roleName }}</small></span>
          <time :datetime="report.publishedAt">发布于 {{ formatDateTime(report.publishedAt) }}</time>
          <span v-if="report.editedAt" class="edited" :title="`编辑 ${report.editCount} 次，最近于 ${formatDateTime(report.editedAt)}`">已编辑</span>
        </div>
        <div v-if="report.tags.length" class="tag-row"><span v-for="tagName in report.tags" :key="tagName">#{{ tagName }}</span></div>
      </header>

      <div v-if="report.media.length" class="media-grid" :class="`media-${Math.min(report.media.length, 3)}`">
        <a v-for="media in report.media" :key="media.id" :href="media.url" target="_blank" rel="noopener noreferrer">
          <img :src="media.url" :alt="media.altText || `${report.title} 的附图`" />
        </a>
      </div>

      <div ref="reportBody" class="report-sections">
        <section class="report-section progress">
          <div class="section-number">01</div><div><h2>本周进展</h2><MarkdownContent :source="report.sections.progress" /></div>
        </section>
        <section class="report-section problem">
          <div class="section-number">02</div><div><h2>遇到的问题</h2><p v-if="report.sections.noBlock" class="no-block">本周无阻塞</p><MarkdownContent v-else :source="report.sections.problem" /></div>
        </section>
        <section class="report-section plan">
          <div class="section-number">03</div><div><h2>下周计划</h2><MarkdownContent :source="report.sections.plan" /></div>
        </section>
        <section class="report-section idea">
          <div class="section-number">04</div><div><h2>想法与灵感</h2><MarkdownContent :source="report.sections.idea || '暂无记录'" /></div>
        </section>
      </div>

      <div v-if="report.viewerState.canInteract" class="engagement-bar">
        <EngagementButton kind="like" :pressed="report.viewerState.liked" :count="report.counts.likes" :busy="likeBusy" label="点赞" @activate="toggleLike" />
        <EngagementButton kind="favorite" :pressed="report.viewerState.favorited" :count="report.counts.favorites" :busy="favoriteBusy" label="收藏" @activate="toggleFavorite" />
        <EngagementButton kind="comment" :count="report.counts.comments" label="评论" @activate="focusComment" />
        <button v-if="report.counts.likes" class="liker-link" type="button" @click="likerListOpen = true"><UsersRound :size="15" /> 点赞成员</button>
        <span class="view-count" title="作者本人不计；同一成员对同一篇 24 小时内只计一次"><Eye :size="17" /> <strong>{{ report.counts.viewUv }}</strong> 人读过</span>
        <button v-if="report.viewerState.favorited" class="group-link" type="button" @click="groupPickerOpen = true"><FolderOpen :size="16" /> 归档分组</button>
      </div>

      <div v-if="report.permissions.canEdit || report.permissions.canDelete || report.permissions.canPin || report.permissions.canFeature" class="manage-bar">
        <RouterLink v-if="report.permissions.canEdit" class="btn" :to="{ name: 'report-edit', params: { id: report.id } }"><PenLine :size="16" /> 编辑</RouterLink>
        <button v-if="report.permissions.canPin" class="btn" type="button" :disabled="manageBusy" @click="togglePin"><Pin :size="16" /> {{ report.pinned ? '取消置顶' : '置顶' }}</button>
        <button v-if="report.permissions.canFeature" class="btn btn-secondary" type="button" :disabled="manageBusy" @click="toggleFeature"><Sparkles :size="16" /> {{ report.featured ? '取消精华' : '确认为精华' }}</button>
        <button v-if="report.permissions.canDelete" class="btn danger-button" type="button" @click="deleteConfirmOpen = true"><Trash2 :size="16" /> 删除</button>
      </div>

      <section v-if="report.viewerState.canInteract" id="comments" class="comments-section" aria-labelledby="comments-heading">
        <header class="comments-heading"><div><p class="eyebrow">Responses</p><h2 id="comments-heading">评论 · {{ report.counts.comments }}</h2></div></header>

        <form class="comment-composer" @submit.prevent="submitComment">
          <CloudAvatar :name="session.user?.name" :src="session.user?.avatarUrl" size="md" />
          <div class="composer-body">
            <div v-if="replyTo" class="replying-to">正在回复 {{ replyTo.anonymous ? '匿名成员' : replyTo.author?.name }}<button type="button" aria-label="取消回复" @click="cancelReply"><X :size="14" /></button></div>
            <textarea id="comment-input" v-model="commentText" class="textarea" :aria-invalid="commentLength > 500" :placeholder="replyTo ? '写下你的回复' : '给作者一点回应，支持纯文本与 emoji'" />
            <div v-if="selectedMentions.length" class="selected-mentions">
              <button v-for="member in selectedMentions" :key="member.id" type="button" @click="removeMention(member.id)">@{{ member.name }} <X :size="12" /></button>
            </div>
            <div class="composer-tools">
              <div class="mention-control">
                <button class="tool-button" type="button" :aria-expanded="mentionOpen" @click="mentionOpen = !mentionOpen"><AtSign :size="16" /> 提及成员</button>
                <div v-if="mentionOpen" class="mention-menu paper-panel">
                  <input v-model.trim="memberSearch" class="input" maxlength="30" placeholder="搜索同部门成员" aria-label="搜索同部门成员" />
                  <p v-if="mentionBusy">正在搜索…</p>
                  <button v-for="member in memberResults" v-else :key="member.id" type="button" @click="addMention(member)"><CloudAvatar :name="member.name" :src="member.avatarUrl" size="sm" /><span>{{ member.name }}<small>{{ member.department.name }}</small></span></button>
                  <p v-if="memberSearch && !mentionBusy && !memberResults.length">没有匹配成员</p>
                </div>
              </div>
              <label v-if="anonymousEnabled" class="anonymous-option"><input v-model="anonymous" type="checkbox" /> 匿名评论</label>
              <span class="comment-count" :class="{ limit: commentLength >= 480 }">{{ commentLength }}/500</span>
              <button class="btn btn-primary send-button" type="submit" :disabled="commentBusy || !commentText.trim() || commentLength > 500"><Send :size="16" /> {{ commentBusy ? '发布中' : '发表' }}</button>
            </div>
          </div>
        </form>

        <CloudLoader v-if="commentsQuery.isPending.value" compact paper label="正在读取评论" />
        <div v-else-if="commentsQuery.isError.value" class="comments-error"><p>评论暂时加载失败</p><button class="btn" type="button" @click="commentsQuery.refetch()">重试</button></div>
        <p v-else-if="!comments.length" class="no-comments">还没有评论，成为第一个回应的人。</p>
        <div v-else class="comment-list">
          <CommentThread v-for="comment in comments" :key="comment.id" :comment="comment" :deleting-id="deletingCommentId" @reply="startReply" @delete="deleteComment" />
          <button v-if="commentPage.hasMore" class="btn load-comments" type="button" :disabled="commentsMoreBusy" @click="loadMoreComments">{{ commentsMoreBusy ? '加载中…' : '加载更多评论' }}</button>
        </div>
      </section>
      <div v-else class="private-interaction"><LockKeyhole :size="20" /><div><strong>这是一份私人记录</strong><p>仅自己可见的周报不开放点赞、评论与收藏，也不计入提交率。</p></div></div>
    </article>

    <FavoriteGroupPicker v-if="groupPickerOpen && report" :report-id="report.id" :selected-ids="report.viewerState.favoriteGroupIds ?? []" @update="setGroupIds" @close="groupPickerOpen = false" />
    <LikerDialog v-if="likerListOpen && report" :report-id="report.id" @close="likerListOpen = false" />

    <div v-if="deleteConfirmOpen" class="dialog-backdrop" role="presentation" @mousedown.self="deleteConfirmOpen = false">
      <section class="confirm-dialog paper-panel" role="dialog" aria-modal="true" aria-labelledby="delete-title">
        <Trash2 :size="28" /><h2 id="delete-title">删除这份周报？</h2><p>周报将被软删除并保留 30 天，其他成员将无法继续查看。</p>
        <div><button class="btn" type="button" @click="deleteConfirmOpen = false">取消</button><button class="btn btn-primary" type="button" :disabled="manageBusy" @click="removeReport">确认删除</button></div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.detail-page { padding-top: 20px; }
.back-button { display: inline-flex; align-items: center; gap: 7px; color: var(--mist); border: 0; background: transparent; padding: 8px 0; font-size: 12px; font-weight: 800; cursor: pointer; transition: transform 180ms; }
.back-button:hover { transform: translateX(-4px); color: var(--cloud); }
.detail-error { display: grid; min-height: 440px; place-items: center; align-content: center; gap: 12px; margin-top: 10px; padding: 30px; text-align: center; }
.detail-error h1 { font-family: var(--font-rounded); font-size: 23px; }
.detail-error p { max-width: 470px; color: var(--ink-soft); font-size: 13px; }
.detail-error > div { display: flex; gap: 10px; }
.dark-cloud { width: 100px; height: 57px; border-radius: 62% 38% 57% 43%; background: var(--canvas-deep); animation: shake 2.7s ease-in-out infinite; }
.report-paper { overflow: hidden; margin-top: 8px; }
.report-header { padding: clamp(24px, 5vw, 48px) clamp(20px, 6vw, 54px) 24px; }
.meta-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; color: var(--ink-soft); font-size: 11px; font-weight: 700; }
.meta-row span { display: inline-flex; align-items: center; gap: 5px; }
.department-chip { color: #006c63; border: 1.5px solid currentColor; border-radius: 999px; padding: 2px 10px; font-weight: 900; }
.meta-row .special { color: #a5001f; border-radius: 4px; background: var(--cloud-pink); padding: 3px 7px; }
.meta-row .feature { color: #594900; background: var(--cloud-yellow); }
.report-header h1 { margin: 16px 0 18px; font-family: var(--font-rounded); font-size: clamp(26px, 5vw, 42px); line-height: 1.32; overflow-wrap: anywhere; }
.author-bar { display: flex; align-items: center; gap: 10px; border-top: 1.5px dashed rgb(16 16 16 / 17%); padding-top: 14px; }
.author-bar > span { display: grid; }
.author-bar strong { font-size: 13px; }
.author-bar small { color: var(--ink-soft); font-size: 10px; }
.author-bar time { margin-left: auto; color: var(--ink-soft); font-size: 10px; }
.author-bar .edited { display: inline-block; margin-left: 4px; border-radius: 4px; background: rgb(16 16 16 / 8%); padding: 2px 6px; font-size: 9px; }
.tag-row { display: flex; gap: 7px; flex-wrap: wrap; margin-top: 13px; }
.tag-row span { color: #00756c; font-size: 12px; font-weight: 800; }
.media-grid { display: grid; max-height: 480px; grid-template-columns: repeat(2, 1fr); gap: 4px; overflow: hidden; border-block: 3px solid var(--pop-black); background: var(--pop-black); }
.media-grid.media-1 { grid-template-columns: 1fr; }
.media-grid a { min-height: 180px; overflow: hidden; background: var(--cloud-blue); }
.media-grid img { width: 100%; height: 100%; object-fit: cover; transition: transform 260ms var(--ease-spring); }
.media-grid a:hover img { transform: scale(1.025); }
.report-sections { display: grid; gap: 4px; padding: 10px clamp(20px, 6vw, 54px) 28px; }
.report-section { display: grid; grid-template-columns: 48px 1fr; gap: 14px; border-left: 5px solid; padding: 22px 0 22px 18px; }
.report-section.progress { border-color: var(--electric-cyan); }
.report-section.problem { border-color: var(--amber); }
.report-section.plan { border-color: var(--cloud-blue); }
.report-section.idea { border-color: var(--pop-yellow); }
.section-number { color: rgb(16 16 16 / 22%); font-family: var(--font-impact); font-size: 24px; line-height: 1.25; }
.report-section h2 { margin-bottom: 8px; font-family: var(--font-rounded); font-size: 17px; }
.no-block { display: inline-block; color: var(--ink); border-radius: 4px; background: rgb(0 229 208 / 17%); padding: 5px 10px; font-size: 13px; font-weight: 800; }
.engagement-bar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; border-block: 1.5px dashed rgb(16 16 16 / 19%); background: rgb(245 198 208 / 12%); padding: 15px clamp(20px, 6vw, 54px); }
.view-count { display: inline-flex; align-items: center; gap: 5px; margin-left: auto; color: var(--ink-soft); font-size: 11px; }
.view-count strong { font-family: var(--font-impact); font-size: 14px; }
.group-link { display: inline-flex; align-items: center; gap: 5px; color: #00756c; border: 0; background: transparent; padding: 6px; font-size: 11px; font-weight: 800; cursor: pointer; }
.liker-link { display: inline-flex; align-items: center; gap: 5px; color: var(--ink-soft); border: 0; background: transparent; padding: 6px; font-size: 10px; font-weight: 800; cursor: pointer; }
.liker-link:hover { color: var(--amber-dark); }
.manage-bar { display: flex; gap: 8px; flex-wrap: wrap; background: rgb(184 203 232 / 16%); padding: 13px clamp(20px, 6vw, 54px); }
.manage-bar .btn { min-height: 36px; padding-block: 6px; }
.danger-button { color: #fff; background: var(--amber-dark); }
.comments-section { padding: 30px clamp(20px, 6vw, 54px) 42px; scroll-margin-top: 90px; }
.comments-heading { margin-bottom: 15px; }
.comments-heading h2 { font-family: var(--font-rounded); font-size: 20px; }
.comment-composer { display: flex; align-items: flex-start; gap: 11px; border-radius: 6px; background: rgb(16 16 16 / 4%); padding: 13px; }
.composer-body { min-width: 0; flex: 1; }
.composer-body .textarea { min-height: 88px; }
.replying-to { display: flex; align-items: center; justify-content: space-between; gap: 8px; color: var(--ink-soft); border-left: 3px solid var(--cloud-blue); margin-bottom: 7px; padding-left: 8px; font-size: 11px; }
.replying-to button { display: grid; width: 28px; height: 28px; place-items: center; border: 0; background: transparent; cursor: pointer; }
.selected-mentions { display: flex; gap: 5px; flex-wrap: wrap; margin-top: 7px; }
.selected-mentions button { display: inline-flex; align-items: center; gap: 3px; color: #006c63; border: 1px solid #008a7f; border-radius: 999px; background: rgb(0 229 208 / 12%); padding: 3px 8px; font-size: 10px; cursor: pointer; }
.composer-tools { display: flex; align-items: center; gap: 10px; margin-top: 8px; }
.mention-control { position: relative; }
.tool-button { display: inline-flex; align-items: center; gap: 4px; color: var(--ink-soft); border: 0; background: transparent; padding: 5px; font-size: 11px; font-weight: 800; cursor: pointer; }
.mention-menu { position: absolute; bottom: calc(100% + 8px); left: 0; z-index: 10; display: grid; width: min(300px, calc(100vw - 70px)); gap: 5px; padding: 10px; }
.mention-menu > button { display: flex; align-items: center; gap: 8px; color: var(--ink); border: 0; border-radius: 4px; background: transparent; padding: 6px; text-align: left; cursor: pointer; }
.mention-menu > button:hover { background: var(--cloud-pink); }
.mention-menu > button span { display: grid; font-size: 12px; font-weight: 800; }
.mention-menu small, .mention-menu p { color: var(--ink-soft); font-size: 10px; }
.anonymous-option { display: flex; align-items: center; gap: 5px; color: var(--ink-soft); font-size: 11px; cursor: pointer; }
.anonymous-option input { accent-color: var(--amber); }
.comment-count { margin-left: auto; color: var(--ink-soft); font-family: var(--font-impact); font-size: 10px; }
.comment-count.limit { color: var(--amber); }
.send-button { min-height: 36px; padding-block: 6px; }
.comments-error, .no-comments { display: flex; min-height: 120px; align-items: center; justify-content: center; gap: 10px; color: var(--ink-soft); font-size: 12px; }
.load-comments { width: 100%; margin-top: 10px; }
.private-interaction { display: flex; align-items: flex-start; gap: 10px; margin: 24px clamp(20px, 6vw, 54px) 38px; border-left: 5px solid var(--cloud-blue); background: rgb(184 203 232 / 16%); padding: 15px; }
.private-interaction strong { font-size: 13px; }
.private-interaction p { color: var(--ink-soft); font-size: 11px; }
.dialog-backdrop { position: fixed; inset: 0; z-index: 1000; display: grid; place-items: center; background: rgb(16 16 16 / 62%); padding: 16px; backdrop-filter: blur(5px); }
.confirm-dialog { display: grid; width: min(100%, 410px); justify-items: start; gap: 10px; padding: 25px; }
.confirm-dialog h2 { font-family: var(--font-rounded); font-size: 20px; }
.confirm-dialog p { color: var(--ink-soft); font-size: 12px; }
.confirm-dialog > div { display: flex; width: 100%; justify-content: flex-end; gap: 8px; margin-top: 6px; }
@media (max-width: 610px) {
  .report-header { padding-inline: 18px; }
  .author-bar { align-items: flex-start; flex-wrap: wrap; }
  .author-bar time { width: 100%; margin-left: 48px; }
  .report-sections { padding-inline: 14px; }
  .report-section { grid-template-columns: 35px 1fr; gap: 7px; padding-left: 10px; }
  .engagement-bar { gap: 5px; padding-inline: 14px; }
  .view-count { width: 100%; margin: 4px 0 0; }
  .comments-section { padding-inline: 14px; }
  .comment-composer { padding: 10px; }
  .comment-composer > :first-child { display: none; }
  .composer-tools { flex-wrap: wrap; }
  .comment-count { margin-left: auto; }
  .send-button { width: 100%; }
}
</style>
