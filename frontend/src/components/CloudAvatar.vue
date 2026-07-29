<script setup lang="ts">
defineProps<{ name?: string; src?: string | null; size?: 'sm' | 'md' | 'lg' }>()
</script>

<template>
  <span class="avatar" :class="`avatar-${size ?? 'md'}`" :title="name">
    <img v-if="src" :src="src" alt="" />
    <span v-else aria-hidden="true">{{ name?.slice(0, 1) || '云' }}</span>
  </span>
</template>

<style scoped>
.avatar {
  display: inline-grid;
  flex: 0 0 auto;
  place-items: center;
  overflow: hidden;
  color: var(--pop-black);
  border: 2px solid var(--pop-black);
  border-radius: 54% 46% 58% 42% / 62% 50% 50% 38%;
  background: radial-gradient(circle at 35% 28%, #fff 0 22%, var(--cloud-pink) 54%, var(--cloud-blue));
  font-weight: 900;
  box-shadow: 2px 2px 0 var(--pop-black);
}
.avatar img { width: 100%; height: 100%; object-fit: cover; }
.avatar-sm { width: 30px; height: 30px; font-size: 11px; }
.avatar-md { width: 38px; height: 38px; font-size: 13px; }
.avatar-lg { width: 56px; height: 56px; font-size: 18px; }
</style>
