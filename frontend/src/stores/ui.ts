import { defineStore } from 'pinia'

export type ToastTone = 'success' | 'error' | 'info'

export interface ToastItem {
  id: number
  message: string
  tone: ToastTone
}

export const useUiStore = defineStore('ui', {
  state: () => ({
    toasts: [] as ToastItem[],
    nextToastId: 1,
  }),
  actions: {
    toast(message: string, tone: ToastTone = 'info') {
      const id = this.nextToastId++
      this.toasts.push({ id, message, tone })
      window.setTimeout(() => this.dismiss(id), 3600)
    },
    dismiss(id: number) {
      this.toasts = this.toasts.filter((item) => item.id !== id)
    },
  },
})
