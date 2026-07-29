import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { authApi, type LoginRequest, type RegisterRequest, type SessionData, type SessionUser } from '@/api'
import { clearUserDrafts } from '@/composables/draftDb'

export const useSessionStore = defineStore('session', () => {
  const user = ref<SessionUser | null>(null)
  const accessExpiresAt = ref<string | null>(null)
  const initialized = ref(false)
  const loading = ref(false)

  const isAuthenticated = computed(() => Boolean(user.value))
  const canViewDashboard = computed(() => user.value?.role === 'LEADER' || user.value?.role === 'ADMIN')
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  function applySession(session: SessionData) {
    user.value = session.user
    accessExpiresAt.value = session.accessExpiresAt
    initialized.value = true
  }

  function expire() {
    user.value = null
    accessExpiresAt.value = null
    initialized.value = true
    loading.value = false
  }

  async function hydrate() {
    if (initialized.value) return
    loading.value = true
    try {
      const session = await authApi.getSession()
      applySession(session)
    } catch {
      user.value = null
      accessExpiresAt.value = null
    } finally {
      initialized.value = true
      loading.value = false
    }
  }

  async function login(request: LoginRequest) {
    loading.value = true
    try {
      const session = await authApi.login(request)
      applySession(session)
    } finally {
      loading.value = false
    }
  }

  async function register(request: RegisterRequest) {
    loading.value = true
    try {
      const session = await authApi.register(request)
      applySession(session)
    } finally {
      loading.value = false
    }
  }

  async function logout() {
    const userId = user.value?.id
    try {
      await authApi.logout()
    } finally {
      if (userId) await clearUserDrafts(userId).catch(() => undefined)
      expire()
    }
  }

  return {
    user,
    accessExpiresAt,
    initialized,
    loading,
    isAuthenticated,
    canViewDashboard,
    isAdmin,
    applySession,
    expire,
    hydrate,
    login,
    register,
    logout,
  }
})
