<script setup lang="ts">
import { ArrowLeft, CloudOff } from 'lucide-vue-next'
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <main class="not-found">
    <section class="paper-panel">
      <span class="lost-cloud" aria-hidden="true"><CloudOff :size="35" /></span>
      <p class="eyebrow">404 · Cloud not found</p>
      <h1>这朵云飘走了</h1>
      <p>页面不存在，或当前账号没有访问权限。</p>
      <div><button class="btn" type="button" @click="router.back()"><ArrowLeft :size="17" /> 返回上页</button><RouterLink class="btn btn-primary" :to="{ name: 'feed' }">前往信息流</RouterLink></div>
    </section>
  </main>
</template>

<style scoped>
.not-found { display: grid; min-height: 100svh; place-items: center; padding: 20px; }
.not-found section { display: grid; width: min(100%, 520px); min-height: 390px; place-items: center; align-content: center; gap: 10px; padding: 35px; text-align: center; }
.lost-cloud { display: grid; width: 110px; height: 66px; place-items: center; color: var(--cloud); border: 3px solid var(--pop-black); border-radius: 58% 42% 62% 38%; background: var(--canvas-deep); box-shadow: 5px 6px 0 var(--pop-black); animation: drift 5s ease-in-out infinite; }
h1 { font-family: var(--font-rounded); font-size: 26px; }
section > p:not(.eyebrow) { color: var(--ink-soft); font-size: 13px; }
section > div { display: flex; gap: 8px; margin-top: 10px; }
</style>
