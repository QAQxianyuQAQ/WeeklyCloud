<script setup lang="ts">
import { AlertCircle, CheckCircle2, Cloud } from 'lucide-vue-next'
import { storeToRefs } from 'pinia'
import { useUiStore } from '@/stores/ui'

const ui = useUiStore()
const { toasts } = storeToRefs(ui)
</script>

<template>
  <div class="toast-region" aria-live="polite" aria-atomic="false">
    <TransitionGroup name="toast">
      <button
        v-for="item in toasts"
        :key="item.id"
        class="toast"
        :class="`toast-${item.tone}`"
        type="button"
        :aria-label="`${item.message}，点击关闭`"
        @click="ui.dismiss(item.id)"
      >
        <CheckCircle2 v-if="item.tone === 'success'" :size="18" aria-hidden="true" />
        <AlertCircle v-else-if="item.tone === 'error'" :size="18" aria-hidden="true" />
        <Cloud v-else :size="18" aria-hidden="true" />
        <span>{{ item.message }}</span>
      </button>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-region {
  position: fixed;
  right: 18px;
  bottom: 20px;
  z-index: 1200;
  display: grid;
  width: min(380px, calc(100vw - 36px));
  gap: 10px;
  pointer-events: none;
}
.toast {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 48px;
  color: var(--pop-black);
  border: 2px solid var(--pop-black);
  border-radius: 6px;
  background: var(--cloud);
  box-shadow: 4px 5px 0 var(--pop-black), 0 16px 28px rgb(16 16 16 / 28%);
  padding: 10px 14px;
  text-align: left;
  pointer-events: auto;
  cursor: pointer;
}
.toast-success { background: var(--electric-cyan); }
.toast-error { color: #fff; background: var(--pop-red); }
.toast-enter-active, .toast-leave-active { transition: opacity 220ms, transform 220ms var(--ease-spring); }
.toast-enter-from, .toast-leave-to { opacity: 0; transform: translateX(25px); }
@media (max-width: 520px) {
  .toast-region { right: 50%; bottom: calc(76px + env(safe-area-inset-bottom)); transform: translateX(50%); }
}
</style>
