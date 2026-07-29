<script setup lang="ts">
import { Settings2, UsersRound } from 'lucide-vue-next'
</script>

<template>
  <nav class="admin-tabs glass" aria-label="后台管理">
    <RouterLink :to="{ name: 'admin-members' }"><UsersRound :size="17" /> 成员与角色</RouterLink>
    <RouterLink :to="{ name: 'admin-settings' }"><Settings2 :size="17" /> 系统设置</RouterLink>
  </nav>
</template>

<style scoped>
.admin-tabs { display: flex; width: fit-content; gap: 3px; margin-bottom: 14px; border-radius: 6px; padding: 3px; }
.admin-tabs a { display: inline-flex; min-height: 38px; align-items: center; gap: 6px; color: var(--mist); border-radius: 4px; padding: 7px 14px; font-size: 11px; font-weight: 900; }
.admin-tabs a.router-link-active { color: #fff; background: var(--pop-red); }
@media (max-width: 480px) { .admin-tabs { display: grid; width: 100%; grid-template-columns: 1fr 1fr; } .admin-tabs a { justify-content: center; } }
</style>
