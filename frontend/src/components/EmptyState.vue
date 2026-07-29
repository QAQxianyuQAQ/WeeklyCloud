<script setup lang="ts">
import type { Component } from 'vue'

withDefaults(defineProps<{
  title: string
  description?: string
  icon?: Component
  actionLabel?: string
}>(), { description: undefined, icon: undefined, actionLabel: undefined })

defineEmits<{ action: [] }>()
</script>

<template>
  <div class="empty-state">
    <span class="lonely-cloud" aria-hidden="true">
      <component :is="icon" v-if="icon" :size="26" />
    </span>
    <h2>{{ title }}</h2>
    <p v-if="description">{{ description }}</p>
    <button v-if="actionLabel" class="btn btn-secondary" type="button" @click="$emit('action')">
      {{ actionLabel }}
    </button>
  </div>
</template>

<style scoped>
.empty-state {
  display: grid;
  min-height: 320px;
  place-items: center;
  align-content: center;
  gap: 10px;
  padding: 36px 20px;
  text-align: center;
}
.lonely-cloud {
  display: grid;
  width: 90px;
  height: 58px;
  place-items: center;
  color: var(--ink);
  border: 2px solid var(--pop-black);
  border-radius: 58% 42% 62% 38% / 52% 62% 38% 48%;
  background: var(--cloud);
  box-shadow: 4px 5px 0 var(--pop-black);
  animation: drift 5s ease-in-out infinite;
}
h2 { font-family: var(--font-rounded); font-size: 18px; }
p { max-width: 440px; color: var(--mist); font-size: 13px; }
.btn { margin-top: 6px; }
</style>
