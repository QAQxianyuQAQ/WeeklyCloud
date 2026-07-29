<script setup lang="ts">
import { CornerUpLeft, Trash2 } from 'lucide-vue-next'
import type { Comment } from '@/api'
import { relativeTime } from '@/utils/date'
import CloudAvatar from './CloudAvatar.vue'

defineProps<{ comment: Comment; deletingId?: string }>()
defineEmits<{ reply: [comment: Comment]; delete: [id: string] }>()
</script>

<template>
  <article class="comment-thread" :class="{ 'author-thread': comment.authorReply }">
    <div class="comment-main">
      <CloudAvatar :name="comment.anonymous ? '匿' : comment.author?.name" :src="comment.author?.avatarUrl" size="sm" />
      <div class="comment-body">
        <header>
          <strong>{{ comment.anonymous ? '匿名成员' : (comment.author?.name ?? '已删除') }}</strong>
          <span v-if="comment.authorReply" class="author-badge">作者</span>
          <time :datetime="comment.createdAt">{{ relativeTime(comment.createdAt) }}</time>
        </header>
        <p :class="{ deleted: comment.deleted }">{{ comment.content }}</p>
        <div v-if="!comment.deleted" class="comment-actions">
          <button type="button" @click="$emit('reply', comment)"><CornerUpLeft :size="14" /> 回复</button>
          <button v-if="comment.canDelete" type="button" :disabled="deletingId === comment.id" @click="$emit('delete', comment.id)">
            <Trash2 :size="14" /> {{ deletingId === comment.id ? '删除中' : '删除' }}
          </button>
        </div>
      </div>
    </div>

    <div v-if="comment.replies.length" class="replies" aria-label="回复">
      <article v-for="reply in comment.replies" :key="reply.id" class="reply" :class="{ 'author-reply': reply.authorReply }">
        <CloudAvatar :name="reply.anonymous ? '匿' : reply.author?.name" :src="reply.author?.avatarUrl" size="sm" />
        <div class="comment-body">
          <header>
            <strong>{{ reply.anonymous ? '匿名成员' : (reply.author?.name ?? '已删除') }}</strong>
            <span v-if="reply.authorReply" class="author-badge">作者</span>
            <time :datetime="reply.createdAt">{{ relativeTime(reply.createdAt) }}</time>
          </header>
          <p :class="{ deleted: reply.deleted }">{{ reply.content }}</p>
          <div v-if="reply.canDelete && !reply.deleted" class="comment-actions">
            <button type="button" :disabled="deletingId === reply.id" @click="$emit('delete', reply.id)">
              <Trash2 :size="14" /> {{ deletingId === reply.id ? '删除中' : '删除' }}
            </button>
          </div>
        </div>
      </article>
    </div>
  </article>
</template>

<style scoped>
.comment-thread { border-top: 1.5px dashed rgb(16 16 16 / 15%); padding: 18px 0; }
.author-thread { border-left: 4px solid var(--cloud-yellow); padding-left: 12px; }
.comment-main, .reply { display: flex; align-items: flex-start; gap: 10px; }
.comment-body { min-width: 0; flex: 1; }
header { display: flex; align-items: center; gap: 7px; min-height: 24px; }
header strong { font-size: 12px; }
header time { margin-left: auto; color: var(--ink-soft); font-size: 10px; }
.author-badge { color: var(--pop-black); border-radius: 999px; background: var(--cloud-yellow); padding: 1px 7px; font-size: 9px; font-weight: 900; }
p { overflow-wrap: anywhere; margin-top: 4px; color: var(--ink-soft); font-size: 13px; line-height: 1.75; white-space: pre-wrap; }
p.deleted { opacity: .55; font-style: italic; }
.comment-actions { display: flex; gap: 12px; margin-top: 6px; }
.comment-actions button { display: inline-flex; align-items: center; gap: 4px; color: var(--ink-soft); border: 0; background: transparent; padding: 2px 0; font-size: 10px; font-weight: 700; cursor: pointer; }
.comment-actions button:hover { color: var(--pop-red); }
.comment-actions button:disabled { opacity: .5; }
.replies { display: grid; gap: 14px; margin: 14px 0 0 48px; border-left: 2px solid rgb(184 203 232 / 45%); padding-left: 14px; }
.reply { border-radius: 5px; background: rgb(184 203 232 / 11%); padding: 10px; }
.reply.author-reply { background: rgb(245 217 140 / 16%); }
@media (max-width: 520px) { .replies { margin-left: 18px; } }
</style>
