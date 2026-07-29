<script setup lang="ts">
import { Eye, LockKeyhole, Pin, Sparkles } from 'lucide-vue-next'
import { computed } from 'vue'
import type { ReportSummary } from '@/api/types'
import CloudAvatar from './CloudAvatar.vue'
import EngagementButton from './EngagementButton.vue'
import { formatDateTime } from '@/utils/date'

const props = defineProps<{
  report: ReportSummary
  index: number
  busyAction?: 'like' | 'favorite' | null
}>()

defineEmits<{ like: []; favorite: []; comment: [] }>()

const shape = computed(() => `shape-${props.index % 6}`)
const tilt = computed(() => `${[-1.2, .8, -0.5, 1.1, -.8, .45][props.index % 6]}deg`)
const roleName = computed(() => ({ MEMBER: '干事', LEADER: '部长', ADMIN: '主席团' })[props.report.author.role])
</script>

<template>
  <article
    class="report-card"
    :class="shape"
    :style="{ '--card-tilt': tilt, '--delay': `${Math.min(index, 8) * 60}ms` }"
  >
    <span class="pin-dot" aria-hidden="true" />
    <div class="card-flags">
      <span class="department">{{ report.department.name }}</span>
      <span v-if="report.pinned" class="flag"><Pin :size="12" /> 置顶</span>
      <span v-if="report.featured" class="flag feature"><Sparkles :size="12" /> 精华</span>
      <span v-if="report.visibility === 'PRIVATE'" class="flag private"><LockKeyhole :size="12" /> 私密</span>
      <span class="week">W{{ String(report.weekNo).padStart(2, '0') }}</span>
    </div>

    <RouterLink class="card-link" :to="{ name: 'report-detail', params: { id: report.id } }">
      <h2>{{ report.title }}</h2>
      <p class="excerpt">{{ report.excerpt }}</p>
    </RouterLink>

    <div v-if="report.tags.length" class="tags" aria-label="标签">
      <span v-for="tag in report.tags.slice(0, 4)" :key="tag">#{{ tag }}</span>
    </div>

    <div class="author-row">
      <CloudAvatar :name="report.author.name" :src="report.author.avatarUrl" size="sm" />
      <span>
        <strong>{{ report.author.name }}</strong>
        <small>{{ roleName }} · {{ formatDateTime(report.publishedAt) }}</small>
      </span>
      <span class="views" title="同一成员 24 小时内只计一次有效阅读">
        <Eye :size="15" aria-hidden="true" /> {{ report.counts.viewUv }}
      </span>
    </div>

    <div v-if="report.viewerState.canInteract" class="card-actions" aria-label="周报互动">
      <EngagementButton
        kind="like"
        :pressed="report.viewerState.liked"
        :count="report.counts.likes"
        :busy="busyAction === 'like'"
        @activate="$emit('like')"
      />
      <EngagementButton kind="comment" :count="report.counts.comments" @activate="$emit('comment')" />
      <EngagementButton
        kind="favorite"
        :pressed="report.viewerState.favorited"
        :count="report.counts.favorites"
        :busy="busyAction === 'favorite'"
        @activate="$emit('favorite')"
      />
    </div>
    <p v-else class="private-note"><LockKeyhole :size="14" /> 私密周报不开放互动</p>
  </article>
</template>

<style scoped>
.report-card {
  position: relative;
  display: flex;
  min-width: 0;
  min-height: 315px;
  flex-direction: column;
  color: var(--ink);
  border: 3px solid var(--pop-black);
  background: var(--cloud);
  box-shadow: var(--shadow-hard), 0 20px 44px rgb(16 16 16 / 24%);
  padding: 25px 24px 21px;
  animation: card-arrive 520ms var(--ease-spring) var(--delay) both;
  transition: transform 260ms var(--ease-spring), box-shadow 260ms, filter 260ms;
}
.report-card:hover { z-index: 4; transform: translateY(-5px) rotate(calc(var(--card-tilt) + .5deg)); box-shadow: 8px 10px 0 var(--pop-black), 0 28px 55px rgb(16 16 16 / 33%); }
.shape-0 { border-radius: 26% 8px 19% 8px / 10% 8px 12% 8px; }
.shape-1 { border-radius: 8px 23% 8px 18% / 8px 11% 8px 15%; }
.shape-2 { border-radius: 22% 8px 8px 16% / 12% 8px 8px 17%; }
.shape-3 { border-radius: 8px 18% 24% 8px / 8px 13% 12% 8px; }
.shape-4 { border-radius: 17% 8px 20% 8px / 12% 8px 15% 8px; }
.shape-5 { border-radius: 8px 22% 8px 19% / 8px 15% 8px 10%; }
.pin-dot {
  position: absolute;
  top: -11px;
  left: 50%;
  width: 18px;
  height: 18px;
  border: 2px solid var(--pop-black);
  border-radius: 50%;
  background: radial-gradient(circle at 32% 30%, var(--yellow) 0%, var(--amber) 55%, var(--amber-dark) 100%);
  box-shadow: 1px 2px 0 var(--pop-black);
  transform: translateX(-50%);
}
.card-flags { display: flex; min-height: 24px; align-items: center; gap: 6px; flex-wrap: wrap; }
.department, .flag {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #00675e;
  border: 1.5px solid currentColor;
  border-radius: 999px;
  padding: 2px 8px;
  font-size: 10px;
  font-weight: 900;
}
.flag { color: var(--rose); }
.flag.feature { color: #645100; background: var(--cloud-yellow); }
.flag.private { color: var(--ink-soft); }
.week { margin-left: auto; color: var(--ink-soft); font-family: var(--font-impact); font-size: 11px; }
.card-link { display: block; margin-top: 12px; }
h2 {
  display: -webkit-box;
  overflow: hidden;
  color: var(--ink);
  font-family: var(--font-rounded);
  font-size: 20px;
  line-height: 1.4;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.card-link:hover h2 { color: var(--amber-dark); }
.excerpt {
  display: -webkit-box;
  overflow: hidden;
  margin-top: 8px;
  color: var(--ink-soft);
  font-size: 12.5px;
  line-height: 1.8;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}
.tags { display: flex; gap: 6px; flex-wrap: wrap; margin: 10px 0 2px; }
.tags span { color: #006d65; font-size: 11px; font-weight: 700; }
.author-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: auto;
  border-top: 1.5px dashed rgb(16 16 16 / 18%);
  padding-top: 12px;
}
.author-row > span { display: grid; min-width: 0; }
.author-row strong { overflow: hidden; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
.author-row small { color: var(--ink-soft); font-size: 10px; }
.author-row .views { display: flex; align-items: center; gap: 4px; margin-left: auto; font-family: var(--font-impact); font-size: 11px; }
.card-actions { display: flex; justify-content: space-between; gap: 5px; margin-top: 11px; }
.private-note { display: flex; align-items: center; gap: 6px; margin-top: 10px; color: var(--ink-soft); font-size: 11px; }
@media (max-width: 430px) {
  .report-card { min-height: 290px; padding: 22px 18px 18px; }
  h2 { font-size: 18px; }
}
</style>
