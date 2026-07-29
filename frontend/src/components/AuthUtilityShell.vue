<script setup lang="ts">
import { ArrowLeft } from 'lucide-vue-next'
import BrandMark from './BrandMark.vue'

defineProps<{ eyebrow: string; title: string; description: string }>()
</script>

<template>
  <main class="utility-page">
    <section class="utility-panel paper-panel">
      <div class="utility-brand"><BrandMark /></div>
      <RouterLink class="back-link" :to="{ name: 'login' }"><ArrowLeft :size="16" /> 返回登录</RouterLink>
      <p class="eyebrow">{{ eyebrow }}</p>
      <h1>{{ title }}</h1>
      <p class="description">{{ description }}</p>
      <slot />
    </section>
  </main>
</template>

<style scoped>
.utility-page { display: grid; min-height: 100svh; place-items: center; padding: 20px; }
.utility-panel { width: min(100%, 500px); padding: clamp(24px, 5vw, 42px); }
.utility-brand { border-radius: 6px; background: var(--canvas-deep); padding: 10px 14px; }
.back-link { display: inline-flex; align-items: center; gap: 7px; margin: 24px 0 20px; color: var(--ink-soft); font-size: 12px; font-weight: 800; }
.back-link:hover { color: var(--pop-red); }
h1 { margin: 3px 0 9px; font-family: var(--font-rounded); font-size: 28px; line-height: 1.3; }
.description { margin-bottom: 23px; color: var(--ink-soft); font-size: 13px; }
</style>
