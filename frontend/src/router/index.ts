import { createRouter, createWebHistory } from 'vue-router'
import { useSessionStore } from '@/stores/session'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash, behavior: 'smooth' }
    if (to.path !== from.path) return { top: 0 }
    return false
  },
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/AuthView.vue'),
      meta: { public: true, title: '登录' },
    },
    {
      path: '/forgot-password',
      name: 'forgot-password',
      component: () => import('@/views/ForgotPasswordView.vue'),
      meta: { public: true, title: '找回密码' },
    },
    {
      path: '/reset-password',
      name: 'reset-password',
      component: () => import('@/views/ResetPasswordView.vue'),
      meta: { public: true, title: '重置密码' },
    },
    {
      path: '/',
      component: () => import('@/components/AppShell.vue'),
      children: [
        { path: '', name: 'feed', component: () => import('@/views/FeedView.vue'), meta: { title: '信息流' } },
        { path: 'reports/new', name: 'report-new', component: () => import('@/views/ReportEditorView.vue'), meta: { title: '写周报' } },
        { path: 'reports/:id', name: 'report-detail', component: () => import('@/views/ReportDetailView.vue'), meta: { title: '周报详情' } },
        { path: 'reports/:id/edit', name: 'report-edit', component: () => import('@/views/ReportEditorView.vue'), meta: { title: '编辑周报' } },
        { path: 'favorites', name: 'favorites', component: () => import('@/views/FavoritesView.vue'), meta: { title: '我的收藏' } },
        { path: 'notifications', name: 'notifications', component: () => import('@/views/NotificationsView.vue'), meta: { title: '通知' } },
        { path: 'dashboard', name: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '部门看板', roles: ['LEADER', 'ADMIN'] } },
        { path: 'admin/members', name: 'admin-members', component: () => import('@/views/AdminMembersView.vue'), meta: { title: '成员与角色', roles: ['ADMIN'] } },
        { path: 'admin/settings', name: 'admin-settings', component: () => import('@/views/AdminSettingsView.vue'), meta: { title: '系统设置', roles: ['ADMIN'] } },
        { path: 'profile', name: 'profile', component: () => import('@/views/ProfileView.vue'), meta: { title: '个人中心' } },
      ],
    },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFoundView.vue'), meta: { public: true, title: '页面不存在' } },
  ],
})

router.beforeEach(async (to) => {
  const session = useSessionStore()
  await session.hydrate()

  if (!to.meta.public && !session.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && session.isAuthenticated) return { name: 'feed' }

  const roles = to.meta.roles as string[] | undefined
  if (roles && (!session.user || !roles.includes(session.user.role))) return { name: 'feed' }
  return true
})

router.afterEach((to) => {
  document.title = `${String(to.meta.title ?? '云上周报')} · NJUPT SACC`
  requestAnimationFrame(() => {
    const heading = document.querySelector<HTMLElement>('main h1')
    if (heading) {
      heading.tabIndex = -1
      heading.focus({ preventScroll: true })
    }
  })
})

export default router
