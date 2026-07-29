import { onBeforeUnmount, onMounted, watch, type Ref } from 'vue'
import type { ViewTrigger } from '@/api'

export function useReportViewTracker(
  article: Ref<HTMLElement | null>,
  enabled: Ref<boolean>,
  onTrigger: (trigger: ViewTrigger) => void | Promise<void>,
) {
  let fired = false
  let visibleStartedAt = 0
  let visibleElapsed = 0
  let dwellTimer: number | undefined

  function fire(trigger: ViewTrigger) {
    if (fired || !enabled.value) return
    fired = true
    window.clearTimeout(dwellTimer)
    window.removeEventListener('scroll', checkScroll)
    void onTrigger(trigger)
  }

  function scheduleDwell() {
    window.clearTimeout(dwellTimer)
    if (fired || !enabled.value || document.hidden) return
    visibleStartedAt = performance.now()
    dwellTimer = window.setTimeout(() => fire('DWELL_3S'), Math.max(0, 3000 - visibleElapsed))
  }

  function handleVisibility() {
    if (document.hidden) {
      if (visibleStartedAt) visibleElapsed += performance.now() - visibleStartedAt
      visibleStartedAt = 0
      window.clearTimeout(dwellTimer)
    } else {
      scheduleDwell()
    }
  }

  function checkScroll() {
    if (fired || !enabled.value || !article.value) return
    const rect = article.value.getBoundingClientRect()
    const halfwayDocumentY = window.scrollY + rect.top + rect.height / 2
    const viewportBottom = window.scrollY + window.innerHeight
    if (viewportBottom >= halfwayDocumentY) fire('SCROLL_HALF')
  }

  onMounted(() => {
    document.addEventListener('visibilitychange', handleVisibility)
    window.addEventListener('scroll', checkScroll, { passive: true })
    scheduleDwell()
    checkScroll()
  })

  watch(enabled, (active) => {
    if (active) {
      scheduleDwell()
      checkScroll()
    } else {
      window.clearTimeout(dwellTimer)
    }
  })

  onBeforeUnmount(() => {
    if (visibleStartedAt) visibleElapsed += performance.now() - visibleStartedAt
    window.clearTimeout(dwellTimer)
    document.removeEventListener('visibilitychange', handleVisibility)
    window.removeEventListener('scroll', checkScroll)
  })

  return { checkScroll }
}
