<script setup lang="ts">
import { RouterView } from 'vue-router'
import RouteWipe from '@/components/RouteWipe.vue'
import ToastHost from '@/components/ToastHost.vue'
</script>

<template>
  <RouterView v-slot="{ Component, route }">
    <Transition name="page" mode="out-in">
      <component :is="Component" :key="route.path" />
    </Transition>
  </RouterView>
  <RouteWipe />
  <ToastHost />
</template>

<style>
.page-enter-active, .page-leave-active { transition: opacity 180ms ease, filter 180ms ease; }
.page-enter-from, .page-leave-to { opacity: 0; filter: blur(3px); }
</style>
