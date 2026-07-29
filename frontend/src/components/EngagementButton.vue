<script setup lang="ts">
import { Bookmark, Heart, MessageCircle } from 'lucide-vue-next'
import { computed, ref, watch, type CSSProperties } from 'vue'

const props = withDefaults(defineProps<{
  kind: 'like' | 'favorite' | 'comment'
  pressed?: boolean
  count: number
  disabled?: boolean
  busy?: boolean
  label?: string
}>(), { pressed: false, disabled: false, busy: false, label: undefined })

defineEmits<{ activate: [] }>()

const celebrating = ref(false)
const countAnimating = ref(false)
const icon = computed(() => ({ like: Heart, favorite: Bookmark, comment: MessageCircle })[props.kind])
const text = computed(() => props.label ?? ({ like: '点赞', favorite: '收藏', comment: '评论' })[props.kind])

const particles = Array.from({ length: 12 }, (_, index) => {
  const angle = (Math.PI * 2 * index) / 12
  const distance = 38 + (index % 3) * 7
  return {
    '--particle-x': `${Math.cos(angle) * distance}px`,
    '--particle-y': `${Math.sin(angle) * distance}px`,
    '--particle-delay': `${(index % 2) * 18}ms`,
  } as CSSProperties
})

watch(() => props.count, () => {
  countAnimating.value = false
  requestAnimationFrame(() => { countAnimating.value = true })
  window.setTimeout(() => { countAnimating.value = false }, 420)
})

watch(() => props.pressed, (pressed, previous) => {
  if (!previous && pressed) {
    celebrating.value = true
    window.setTimeout(() => { celebrating.value = false }, props.kind === 'like' ? 620 : 500)
  }
})
</script>

<template>
  <button
    class="engagement"
    :class="[kind, { active: pressed, celebrating }]"
    type="button"
    :aria-label="`${text}，当前 ${count}`"
    :aria-pressed="kind === 'comment' ? undefined : pressed"
    :disabled="disabled || busy"
    @click="$emit('activate')"
  >
    <span class="effect" aria-hidden="true">
      <template v-if="kind === 'like'">
        <i class="star-ring" />
        <i v-for="(_, index) in particles" :key="index" class="particle" :style="particles[index]" />
      </template>
    </span>
    <component :is="icon" class="action-icon" :size="17" :fill="pressed ? 'currentColor' : 'none'" aria-hidden="true" />
    <span class="action-label">{{ text }}</span>
    <span class="action-count" :class="{ 'number-pop': countAnimating }" aria-live="polite">{{ count }}</span>
  </button>
</template>

<style scoped>
.engagement {
  position: relative;
  display: inline-flex;
  min-width: 0;
  min-height: 36px;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--ink-soft);
  border: 1.5px solid rgb(16 16 16 / 21%);
  border-radius: 999px;
  background: transparent;
  padding: 6px 10px;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
  transition: transform 220ms var(--ease-spring), background 180ms, color 180ms, border-color 180ms;
}
.engagement:hover:not(:disabled) { transform: translateY(-2px); background: rgb(16 16 16 / 6%); }
.engagement:disabled { cursor: not-allowed; opacity: .5; }
.engagement.like.active { color: var(--pop-red); border-color: var(--pop-red); }
.engagement.favorite.active { color: #007f74; border-color: var(--electric-cyan); background: rgb(0 229 208 / 12%); }
.action-count { min-width: 1.4em; font-family: var(--font-impact); font-size: 12px; }
.effect { position: absolute; inset: 50% auto auto 18px; width: 1px; height: 1px; pointer-events: none; }
.star-ring, .particle { position: absolute; left: 0; top: 0; opacity: 0; pointer-events: none; }
.star-ring {
  width: 18px;
  height: 18px;
  margin: -9px;
  background: var(--pop-yellow);
  clip-path: polygon(50% 0, 61% 35%, 98% 35%, 68% 57%, 79% 91%, 50% 70%, 21% 91%, 32% 57%, 2% 35%, 39% 35%);
  box-shadow: 0 0 0 3px var(--pop-red);
}
.particle {
  width: 12px;
  height: 8px;
  margin: -4px -6px;
  border: 1px solid rgb(16 16 16 / 25%);
  border-radius: 62% 38% 55% 45%;
  background: var(--cloud-pink);
}
.particle:nth-of-type(3n) { background: var(--cloud-blue); }
.particle:nth-of-type(4n) { background: var(--cloud-yellow); }
.celebrating.like .star-ring { animation: star-impact 560ms var(--ease-spring); }
.celebrating.like .particle { animation: particle-burst 590ms var(--ease-spring) var(--particle-delay); }
.celebrating.favorite .action-icon :deep(path) {
  stroke-dasharray: 40;
  animation: bookmark-draw 480ms ease-out;
}
@keyframes star-impact {
  0% { opacity: 1; transform: scale(.4) rotate(0); }
  100% { opacity: 0; transform: scale(4.4) rotate(72deg); }
}
@keyframes particle-burst {
  0% { opacity: 1; transform: translate(0) scale(1); filter: blur(0); }
  100% { opacity: 0; transform: translate(var(--particle-x), var(--particle-y)) scale(.25); filter: blur(2px); }
}
@keyframes bookmark-draw { from { stroke-dashoffset: 40; } to { stroke-dashoffset: 0; } }
@media (max-width: 430px) { .action-label { display: none; } }
@media (prefers-reduced-motion: reduce) { .effect { display: none; } }
</style>
