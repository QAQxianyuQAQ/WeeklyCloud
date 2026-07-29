<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const active = ref(false)
let timer: number | undefined

watch(() => route.fullPath, () => {
  window.clearTimeout(timer)
  active.value = false
  requestAnimationFrame(() => {
    active.value = true
    timer = window.setTimeout(() => { active.value = false }, 760)
  })
})
</script>

<template>
  <div class="route-wipe" :class="{ active }" aria-hidden="true">
    <span />
  </div>
</template>

<style scoped>
.route-wipe { position: fixed; inset: 0; z-index: 1100; overflow: hidden; pointer-events: none; }
.route-wipe span {
  position: absolute;
  inset: -28% -32%;
  background:
    radial-gradient(circle at 18% 28%, var(--cloud-pink) 0 3%, transparent 3.3%),
    radial-gradient(circle at 76% 66%, var(--cloud-yellow) 0 2%, transparent 2.3%),
    var(--pop-red);
  transform: translateX(-145%) skewX(-25deg);
}
.route-wipe.active span { animation: wipe 720ms var(--ease-pop) both; }
@keyframes wipe {
  0% { transform: translateX(-145%) skewX(-25deg); }
  46%, 54% { transform: translateX(0) skewX(-25deg); }
  100% { transform: translateX(145%) skewX(-25deg); }
}
@media (prefers-reduced-motion: reduce) {
  .route-wipe.active span { animation-name: wipe-fade; }
  @keyframes wipe-fade { 0%, 100% { opacity: 0; } 50% { opacity: .22; } }
}
</style>
