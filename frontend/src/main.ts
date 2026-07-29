import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { VueQueryPlugin, QueryClient } from '@tanstack/vue-query'
import App from './App.vue'
import { SESSION_EXPIRED_EVENT, SESSION_REFRESHED_EVENT, type SessionData } from './api'
import router from './router'
import { useSessionStore } from './stores/session'
import { useUiStore } from './stores/ui'
import './styles/tokens.css'
import './styles/reset.css'
import './styles/motion.css'
import './styles/global.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)
app.use(router)
app.use(VueQueryPlugin, {
  queryClient: new QueryClient({
    defaultOptions: {
      queries: { staleTime: 20_000, retry: 1, refetchOnWindowFocus: false },
      mutations: { retry: 0 },
    },
  }),
})

window.addEventListener(SESSION_REFRESHED_EVENT, (event) => {
  const session = (event as CustomEvent<SessionData>).detail
  if (session?.user) useSessionStore(pinia).applySession(session)
})

let handlingSessionExpiry = false
window.addEventListener(SESSION_EXPIRED_EVENT, () => {
  if (handlingSessionExpiry) return
  handlingSessionExpiry = true
  const session = useSessionStore(pinia)
  const ui = useUiStore(pinia)
  const currentRoute = router.currentRoute.value
  const redirect = currentRoute.meta.public ? undefined : currentRoute.fullPath
  session.expire()
  ui.toast('登录已过期，请重新登录', 'error')

  if (currentRoute.name === 'login') {
    handlingSessionExpiry = false
    return
  }
  void router.replace({
    name: 'login',
    query: redirect ? { redirect } : undefined,
  }).finally(() => { handlingSessionExpiry = false })
})

app.mount('#app')
