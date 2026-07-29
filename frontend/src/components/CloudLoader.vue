<script setup lang="ts">
withDefaults(defineProps<{ label?: string; compact?: boolean; paper?: boolean }>(), {
  label: '正在汇聚云上内容',
  compact: false,
  paper: false,
})
</script>

<template>
  <div class="loader" :class="{ compact, paper }" role="status">
    <span class="stream stream-one" aria-hidden="true" />
    <span class="stream stream-two" aria-hidden="true" />
    <span class="stream stream-three" aria-hidden="true" />
    <span class="label">{{ label }}</span>
  </div>
</template>

<style scoped>
.loader {
  display: grid;
  width: min(100%, 360px);
  min-height: 220px;
  place-items: center;
  align-content: center;
  gap: 7px;
  margin: auto;
}
.loader.compact { min-height: 92px; }
.loader.paper .stream-one { background: var(--cloud-blue); }
.loader.paper .stream-two { background: var(--cloud-pink); }
.loader.paper .stream-three { background: var(--cloud-yellow); }
.loader.paper .label { color: var(--ink-soft); }
.stream {
  width: 128px;
  height: 17px;
  border-radius: 60% 40% 55% 45%;
  background: var(--cloud);
  animation: cloud-stream 1.6s ease-in-out infinite;
  filter: drop-shadow(0 4px 8px rgb(16 16 16 / 18%));
}
.stream-two {
  width: 88px;
  margin-top: -13px;
  background: var(--cloud-pink);
  animation-delay: -520ms;
}
.stream-three {
  width: 110px;
  margin-top: -11px;
  background: var(--cloud-blue);
  animation-delay: -960ms;
}
.label { margin-top: 10px; color: var(--mist); font-size: 12px; font-weight: 700; }
</style>
