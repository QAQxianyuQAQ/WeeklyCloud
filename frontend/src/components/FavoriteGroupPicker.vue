<script setup lang="ts">
import { Check, FolderPlus, X } from 'lucide-vue-next'
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ApiError, favoritesApi, type FavoriteGroup } from '@/api'
import { useUiStore } from '@/stores/ui'
import CloudLoader from './CloudLoader.vue'

const props = defineProps<{ reportId: string; selectedIds: string[] }>()
const emit = defineEmits<{ close: []; update: [ids: string[]] }>()
const ui = useUiStore()
const groups = ref<FavoriteGroup[]>([])
const selected = ref(new Set(props.selectedIds))
const loading = ref(true)
const busyId = ref('')
const newName = ref('')
const creating = ref(false)
const error = ref('')

async function load() {
  loading.value = true
  try { groups.value = await favoritesApi.listGroups() }
  catch (reason) { error.value = reason instanceof ApiError ? reason.message : '收藏分组加载失败' }
  finally { loading.value = false }
}

async function toggle(group: FavoriteGroup) {
  if (busyId.value) return
  const wasSelected = selected.value.has(group.id)
  busyId.value = group.id
  if (wasSelected) selected.value.delete(group.id)
  else selected.value.add(group.id)
  selected.value = new Set(selected.value)
  try {
    const state = wasSelected
      ? await favoritesApi.removeFromGroup(group.id, props.reportId)
      : await favoritesApi.addToGroup(group.id, props.reportId)
    selected.value = new Set(state.groupIds)
    emit('update', state.groupIds)
  } catch (reason) {
    if (wasSelected) selected.value.add(group.id)
    else selected.value.delete(group.id)
    selected.value = new Set(selected.value)
    ui.toast(reason instanceof ApiError ? reason.message : '分组更新失败', 'error')
  } finally { busyId.value = '' }
}

async function createGroup() {
  const name = newName.value.trim()
  if (!name || creating.value) return
  creating.value = true
  try {
    const group = await favoritesApi.createGroup({ name })
    groups.value.push(group)
    newName.value = ''
    await toggle(group)
  } catch (reason) { ui.toast(reason instanceof ApiError ? reason.message : '分组创建失败', 'error') }
  finally { creating.value = false }
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') emit('close')
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
  void load()
})
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeydown))
</script>

<template>
  <div class="dialog-backdrop" role="presentation" @mousedown.self="$emit('close')">
    <section class="group-dialog paper-panel" role="dialog" aria-modal="true" aria-labelledby="group-title">
      <header>
        <div><p class="eyebrow">Knowledge folders</p><h2 id="group-title">归档到收藏分组</h2></div>
        <button class="close-button" type="button" aria-label="关闭" autofocus @click="$emit('close')"><X :size="20" /></button>
      </header>
      <CloudLoader v-if="loading" compact paper label="正在读取收藏分组" />
      <p v-else-if="error" class="error-banner">{{ error }}</p>
      <div v-else class="group-list">
        <button v-for="group in groups" :key="group.id" type="button" :aria-pressed="selected.has(group.id)" :disabled="Boolean(busyId)" @click="toggle(group)">
          <span>{{ group.name }} <small>{{ group.itemCount }} 篇</small></span>
          <Check v-if="selected.has(group.id)" :size="18" />
        </button>
        <p v-if="!groups.length" class="no-groups">还没有自建分组</p>
      </div>
      <form class="create-row" @submit.prevent="createGroup">
        <input v-model="newName" class="input" maxlength="30" placeholder="新分组名称" aria-label="新分组名称" />
        <button class="btn btn-cyan btn-icon" type="submit" :disabled="creating || !newName.trim()" aria-label="创建分组"><FolderPlus :size="18" /></button>
      </form>
      <button class="btn btn-primary done-button" type="button" @click="$emit('close')">完成</button>
    </section>
  </div>
</template>

<style scoped>
.dialog-backdrop { position: fixed; inset: 0; z-index: 1000; display: grid; place-items: center; background: rgb(16 16 16 / 62%); padding: 16px; backdrop-filter: blur(5px); }
.group-dialog { width: min(100%, 440px); max-height: min(680px, calc(100svh - 32px)); overflow: auto; padding: 24px; }
header { display: flex; align-items: flex-start; justify-content: space-between; gap: 14px; margin-bottom: 18px; }
h2 { font-family: var(--font-rounded); font-size: 20px; }
.close-button { display: grid; width: 38px; height: 38px; place-items: center; border: 0; border-radius: 50%; background: rgb(16 16 16 / 8%); cursor: pointer; }
.group-list { display: grid; gap: 7px; max-height: 280px; overflow: auto; }
.group-list button { display: flex; min-height: 45px; align-items: center; justify-content: space-between; color: var(--ink); border: 1.5px solid rgb(16 16 16 / 15%); border-radius: 5px; background: transparent; padding: 9px 12px; text-align: left; cursor: pointer; }
.group-list button[aria-pressed="true"] { border-color: #008a7f; background: rgb(0 229 208 / 15%); }
.group-list small { color: var(--ink-soft); }
.no-groups { color: var(--ink-soft); padding: 16px 0; font-size: 12px; }
.create-row { display: grid; grid-template-columns: 1fr auto; gap: 8px; margin-top: 14px; }
.done-button { width: 100%; margin-top: 14px; }
</style>
