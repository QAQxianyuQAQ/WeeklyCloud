<script setup lang="ts">
import {
  BarChart3,
  Bell,
  Bookmark,
  ChevronDown,
  FilePenLine,
  LayoutGrid,
  LogOut,
  ShieldCheck,
  UserRound,
} from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { notificationsApi } from '@/api'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'
import BrandMark from './BrandMark.vue'
import CloudAvatar from './CloudAvatar.vue'

const session = useSessionStore()
const ui = useUiStore()
const route = useRoute()
const router = useRouter()
const menuOpen = ref(false)
const unreadCount = ref(0)
let unreadTimer: number | undefined

const primaryItems = computed(() => [
  { name: 'feed', label: '信息流', icon: LayoutGrid },
  { name: 'report-new', label: '写周报', icon: FilePenLine },
  { name: 'favorites', label: '收藏夹', icon: Bookmark },
  ...(session.canViewDashboard ? [{ name: 'dashboard', label: '看板', icon: BarChart3 }] : []),
  ...(session.isAdmin ? [{ name: 'admin-members', label: '管理', icon: ShieldCheck }] : []),
])

const roleLabel = computed(() => ({ MEMBER: '干事', LEADER: '部长', ADMIN: '主席团' })[session.user?.role ?? 'MEMBER'])

async function loadUnread() {
  try {
    unreadCount.value = (await notificationsApi.getUnreadCount()).unreadCount
  } catch {
    // Notification count is non-blocking; the page remains fully usable.
  }
}

async function signOut() {
  menuOpen.value = false
  try {
    await session.logout()
    ui.toast('已安全退出登录', 'success')
    await router.replace({ name: 'login' })
  } catch {
    ui.toast('本地会话已清除', 'info')
    await router.replace({ name: 'login' })
  }
}

onMounted(() => {
  void loadUnread()
  unreadTimer = window.setInterval(loadUnread, 60_000)
})
onBeforeUnmount(() => window.clearInterval(unreadTimer))
</script>

<template>
  <div class="app-shell">
    <a class="skip-link" href="#main-content">跳到主要内容</a>
    <header class="topbar">
      <div class="navbar glass">
        <BrandMark />

        <nav class="desktop-nav" aria-label="主导航">
          <RouterLink
            v-for="item in primaryItems"
            :key="item.name"
            :to="{ name: item.name }"
            :aria-current="route.name === item.name || (item.name === 'admin-members' && route.name === 'admin-settings') ? 'page' : undefined"
          >
            <component :is="item.icon" :size="16" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </RouterLink>
        </nav>

        <div class="nav-actions">
          <RouterLink class="icon-button" :to="{ name: 'notifications' }" aria-label="通知">
            <Bell :size="19" aria-hidden="true" />
            <span v-if="unreadCount" class="unread-badge">{{ unreadCount > 99 ? '99+' : unreadCount }}</span>
          </RouterLink>
          <button class="profile-trigger" type="button" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            <span class="identity">
              <strong>{{ session.user?.name }}</strong>
              <small>{{ session.user?.department.name }} · {{ roleLabel }}</small>
            </span>
            <CloudAvatar :name="session.user?.name" :src="session.user?.avatarUrl" size="sm" />
            <ChevronDown :size="15" aria-hidden="true" />
          </button>
        </div>

        <Transition name="menu">
          <div v-if="menuOpen" class="profile-menu paper-panel">
            <RouterLink :to="{ name: 'profile' }" @click="menuOpen = false">
              <UserRound :size="17" aria-hidden="true" /> 个人中心
            </RouterLink>
            <button type="button" @click="signOut">
              <LogOut :size="17" aria-hidden="true" /> 退出登录
            </button>
          </div>
        </Transition>
      </div>
    </header>

    <button v-if="menuOpen" class="menu-scrim" type="button" aria-label="关闭用户菜单" @click="menuOpen = false" />

    <main id="main-content">
      <RouterView />
    </main>

    <footer class="site-footer">
      <strong>Weekly Cloud</strong>
      <span>NJUPT · SACC · 计算机学院 软件学院 网络空间安全学院院科协</span>
    </footer>

    <nav class="mobile-nav glass" aria-label="移动端主导航">
      <RouterLink
        v-for="item in primaryItems"
        :key="item.name"
        :to="{ name: item.name }"
        :aria-current="route.name === item.name || (item.name === 'admin-members' && route.name === 'admin-settings') ? 'page' : undefined"
      >
        <component :is="item.icon" :size="20" aria-hidden="true" />
        <span>{{ item.label }}</span>
      </RouterLink>
      <RouterLink :to="{ name: 'profile' }" :aria-current="route.name === 'profile' ? 'page' : undefined">
        <UserRound :size="20" aria-hidden="true" />
        <span>我的</span>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.app-shell { min-height: 100vh; }
.skip-link {
  position: fixed;
  top: 8px;
  left: 10px;
  z-index: 1600;
  color: var(--pop-black);
  border: 2px solid var(--pop-black);
  background: var(--pop-yellow);
  padding: 7px 12px;
  transform: translateY(-150%);
}
.skip-link:focus { transform: translateY(0); }
.topbar { position: sticky; top: 0; z-index: 800; padding: 10px clamp(12px, 3vw, 36px) 0; }
.navbar {
  position: relative;
  display: flex;
  min-height: 62px;
  align-items: center;
  gap: 18px;
  border-radius: 8px;
  padding: 8px 12px 8px 17px;
}
.desktop-nav { display: flex; align-items: center; gap: 3px; margin-left: auto; }
.desktop-nav a {
  position: relative;
  display: flex;
  min-height: 40px;
  align-items: center;
  gap: 7px;
  overflow: hidden;
  border-radius: 5px;
  padding: 8px 12px;
  color: var(--mist);
  font-size: 13px;
  font-weight: 800;
  isolation: isolate;
}
.desktop-nav a::before {
  position: absolute;
  inset: 0;
  z-index: -1;
  content: "";
  background: var(--pop-red);
  transform: translateX(-108%) skewX(-18deg);
  transition: transform 180ms steps(4, end);
}
.desktop-nav a:hover::before, .desktop-nav a[aria-current="page"]::before { transform: translateX(0) skewX(-18deg); }
.desktop-nav a:hover, .desktop-nav a[aria-current="page"] { color: #fff; }
.nav-actions { display: flex; align-items: center; gap: 8px; }
.icon-button {
  position: relative;
  display: grid;
  width: 42px;
  height: 42px;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid var(--glass-stroke);
  border-radius: 50%;
  background: rgb(253 246 236 / 8%);
  transition: transform 220ms var(--ease-spring), background 180ms;
}
.icon-button:hover { transform: translateY(-2px) rotate(-5deg); background: var(--glass-strong); }
.unread-badge {
  position: absolute;
  top: -4px;
  right: -4px;
  display: grid;
  min-width: 19px;
  height: 19px;
  place-items: center;
  color: #fff;
  border: 2px solid var(--canvas-deep);
  border-radius: 999px;
  background: var(--pop-red);
  padding: 0 4px;
  font-family: var(--font-impact);
  font-size: 9px;
}
.profile-trigger {
  display: flex;
  min-height: 44px;
  align-items: center;
  gap: 8px;
  color: var(--cloud);
  border: 1px solid var(--glass-stroke);
  border-radius: 6px;
  background: rgb(253 246 236 / 7%);
  padding: 5px 8px 5px 11px;
  cursor: pointer;
}
.identity { display: grid; text-align: right; line-height: 1.25; }
.identity strong { max-width: 92px; overflow: hidden; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
.identity small { color: var(--mist); font-size: 9px; }
.profile-menu { position: absolute; top: calc(100% + 9px); right: 8px; z-index: 2; width: 180px; padding: 7px; }
.profile-menu a, .profile-menu button {
  display: flex;
  width: 100%;
  min-height: 40px;
  align-items: center;
  gap: 9px;
  color: var(--ink);
  border: 0;
  border-radius: 4px;
  background: transparent;
  padding: 8px 10px;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}
.profile-menu a:hover, .profile-menu button:hover { background: var(--cloud-pink); }
.menu-scrim { position: fixed; inset: 0; z-index: 790; border: 0; background: transparent; }
.menu-enter-active, .menu-leave-active { transition: opacity 160ms, transform 160ms var(--ease-spring); }
.menu-enter-from, .menu-leave-to { opacity: 0; transform: translateY(-8px); }
.site-footer {
  display: grid;
  place-items: center;
  gap: 4px;
  padding: 22px 16px 38px;
  color: rgb(253 246 236 / 52%);
  text-align: center;
  font-size: 10px;
}
.site-footer strong { font-family: var(--font-display); font-size: 18px; font-style: italic; }
.mobile-nav { display: none; }
@media (max-width: 940px) {
  .desktop-nav { display: none; }
  .nav-actions { margin-left: auto; }
}
@media (max-width: 620px) {
  .topbar { padding: 8px 8px 0; }
  .navbar { min-height: 56px; padding: 6px 8px 6px 12px; }
  .identity, .profile-trigger > svg { display: none; }
  .profile-trigger { min-height: 40px; border: 0; background: transparent; padding: 2px; }
  .icon-button { width: 39px; height: 39px; }
  .site-footer { padding-bottom: 94px; }
  .mobile-nav {
    position: fixed;
    right: 8px;
    bottom: max(8px, env(safe-area-inset-bottom));
    left: 8px;
    z-index: 850;
    display: grid;
    grid-auto-columns: 1fr;
    grid-auto-flow: column;
    min-height: 61px;
    border-radius: 8px;
    padding: 5px;
  }
  .mobile-nav a {
    position: relative;
    display: grid;
    min-width: 0;
    place-items: center;
    align-content: center;
    gap: 2px;
    overflow: hidden;
    color: var(--mist);
    border-radius: 5px;
    font-size: 9px;
    font-weight: 800;
  }
  .mobile-nav a[aria-current="page"] { color: #fff; background: var(--pop-red); }
}
</style>
