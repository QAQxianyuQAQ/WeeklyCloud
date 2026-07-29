import { expect, test, type Page, type Route } from '@playwright/test'

const department = { id: '1', code: 'TECH', name: '技术部' }
const author = { id: '7', name: '林一舟', avatarUrl: null, department, role: 'MEMBER' }
const session = {
  code: 'OK',
  message: 'success',
  data: {
    user: {
      ...author,
      studentNo: 'B23090101',
      schoolEmail: 'student@njupt.edu.cn',
      status: 'ACTIVE',
      permissions: ['REPORT_CREATE', 'REPORT_INTERACT'],
    },
    accessExpiresAt: '2026-07-29T10:00:00Z',
  },
  requestId: 'e2e-session',
}

const reports = [
  {
    id: '101',
    title: '登录模块联调完成，踩了三个 Cookie 的坑',
    author,
    department,
    weekYear: 2026,
    weekNo: 31,
    weekStart: '2026-07-27',
    weekEnd: '2026-08-02',
    visibility: 'ALL',
    excerpt: '完成登录、刷新令牌和 CSRF 联调，记录了 SameSite、本地 Secure Cookie 与刷新并发三个关键问题。',
    tags: ['前端', '联调'],
    counts: { viewUv: 42, likes: 18, comments: 2, favorites: 7 },
    viewerState: { liked: false, favorited: false, favoriteGroupIds: [], canInteract: true },
    publishedAt: '2026-07-29T05:30:00Z',
    editedAt: null,
    pinned: true,
    featured: true,
  },
  {
    id: '102',
    title: '招新海报第三稿定稿，半调网点比渐变更抓眼',
    author: { ...author, id: '8', name: '苏见月', department: { id: '2', code: 'PR', name: '宣传部' }, role: 'LEADER' },
    department: { id: '2', code: 'PR', name: '宣传部' },
    weekYear: 2026,
    weekNo: 31,
    weekStart: '2026-07-27',
    weekEnd: '2026-08-02',
    visibility: 'ALL',
    excerpt: '统一了招新主视觉的网点密度和印刷色，移动端海报标题也重新做了动态字号适配。',
    tags: ['视觉', '招新'],
    counts: { viewUv: 36, likes: 24, comments: 1, favorites: 11 },
    viewerState: { liked: true, favorited: true, favoriteGroupIds: ['3'], canInteract: true },
    publishedAt: '2026-07-29T04:00:00Z',
    editedAt: null,
    pinned: false,
    featured: true,
  },
  {
    id: '103',
    title: '算法分享会第二期：从暴力到单调栈',
    author: { ...author, id: '9', name: '郑清和', department: { id: '3', code: 'ACADEMIC', name: '学术部' } },
    department: { id: '3', code: 'ACADEMIC', name: '学术部' },
    weekYear: 2026,
    weekNo: 31,
    weekStart: '2026-07-27',
    weekEnd: '2026-08-02',
    visibility: 'DEPARTMENT',
    excerpt: '完成例题筛选和讲义结构，把复杂度变化拆成三轮对照，让第一次接触的同学也能跟上。',
    tags: ['算法', '分享会'],
    counts: { viewUv: 29, likes: 15, comments: 0, favorites: 9 },
    viewerState: { liked: false, favorited: false, favoriteGroupIds: [], canInteract: true },
    publishedAt: '2026-07-28T12:00:00Z',
    editedAt: null,
    pinned: false,
    featured: false,
  },
]

const reportDetail = {
  ...reports[0],
  sections: {
    progress: '完成登录、刷新令牌与 CSRF 联调。\n\n- 修复 SameSite 配置\n- 合并并发刷新请求\n- 补齐失败回滚',
    problem: '本地环境的 Secure Cookie 与生产配置不同，最初误判为接口没有设置 Cookie。',
    noBlock: false,
    plan: '补齐登录锁定、会话过期和跨页面编辑冲突的端到端测试。',
    idea: '> 把常见联调问题整理成换届手册，减少重复排查。',
  },
  media: [],
  permissions: { canEdit: true, canDelete: true, canPin: false, canFeature: false, canDeleteComments: true },
  version: 2,
  editCount: 1,
}

function json(route: Route, body: unknown, status = 200) {
  return route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(body) })
}

async function unauthenticatedApi(page: Page) {
  await page.route('**/api/v1/**', (route) => json(route, {
    code: 'AUTH_REQUIRED', message: '请先登录', data: null, requestId: 'e2e-auth',
  }, 401))
}

async function authenticatedApi(page: Page, role: 'MEMBER' | 'LEADER' | 'ADMIN' = 'MEMBER', userId = '7') {
  const state = { viewEvents: 0 }
  const activeSession = {
    ...session,
    data: {
      ...session.data,
      user: {
        ...session.data.user,
        id: userId,
        name: userId === author.id ? session.data.user.name : '沈云',
        role,
        permissions: role === 'MEMBER'
          ? ['REPORT_CREATE', 'REPORT_INTERACT']
          : ['REPORT_CREATE', 'REPORT_INTERACT', 'DASHBOARD_VIEW'],
      },
    },
  }
  await page.route('**/api/v1/**', (route) => {
    const url = new URL(route.request().url())
    if (url.pathname.endsWith('/auth/session')) return json(route, activeSession)
    if (url.pathname.endsWith('/notifications/unread-count')) return json(route, { code: 'OK', message: 'success', data: { unreadCount: 3 }, requestId: 'e2e-unread' })
    if (url.pathname.endsWith('/notifications')) return json(route, { code: 'OK', message: 'success', data: { items: [{ id: 'n1', type: 'REPORT_LIKED', title: '3 位成员点赞了你的周报', read: false, readAt: null, createdAt: '2026-07-29T06:00:00Z', payload: { reportId: '101' } }], page: { hasMore: false, nextCursor: null }, unreadCount: 1 }, requestId: 'e2e-notifications' })
    if (url.pathname.endsWith('/departments')) return json(route, { code: 'OK', message: 'success', data: [department, { id: '2', code: 'PR', name: '宣传部' }, { id: '3', code: 'ACADEMIC', name: '学术部' }], requestId: 'e2e-departments' })
    if (url.pathname.endsWith('/favorite-groups')) return json(route, { code: 'OK', message: 'success', data: [{ id: '3', name: '技术踩坑', itemCount: 1, createdAt: '2026-07-20T04:00:00Z', updatedAt: '2026-07-29T04:00:00Z' }], requestId: 'e2e-groups' })
    if (url.pathname.endsWith('/favorites')) return json(route, { code: 'OK', message: 'success', data: { items: [{ ...reports[0], favoritedAt: '2026-07-29T06:00:00Z', groupIds: ['3'], viewerState: { ...reports[0].viewerState, favorited: true, favoriteGroupIds: ['3'] } }], page: { hasMore: false, nextCursor: null } }, requestId: 'e2e-favorites' })
    if (url.pathname.endsWith('/me/profile')) return json(route, { code: 'OK', message: 'success', data: { ...activeSession.data.user, bio: '负责前端工程与联调。', createdAt: '2025-09-01T00:00:00Z' }, requestId: 'e2e-profile' })
    if (url.pathname.endsWith('/analytics/me')) return json(route, { code: 'OK', message: 'success', data: { from: '2026-02-01', to: '2026-07-29', reports: 18, views: 542, likes: 126, comments: 48, favorites: 73 }, requestId: 'e2e-personal-analytics' })
    if (url.pathname.endsWith('/analytics/departments/1')) return json(route, { code: 'OK', message: 'success', data: { department, weekYear: 2026, weekNo: 31, expectedMembers: 12, submittedMembers: 9, submissionRate: 0.75, averageViews: 31.5, interactionDistribution: { withInteraction: 7, withoutInteraction: 2 }, topReports: [{ report: reports[0], interactionScore: 118 }] }, requestId: 'e2e-dashboard' })
    if (url.pathname.endsWith('/admin/users')) return json(route, { code: 'OK', message: 'success', data: { items: [{ ...activeSession.data.user, bio: null, createdAt: '2025-09-01T00:00:00Z', lastLoginAt: '2026-07-29T06:00:00Z', failedLoginCount: 0, lockedUntil: null, tokenVersion: 2 }, { ...author, id: '18', name: '苏见月', studentNo: 'B23090102', schoolEmail: 'sujianyue@njupt.edu.cn', status: 'ACTIVE', permissions: ['REPORT_CREATE'], bio: null, createdAt: '2025-09-01T00:00:00Z', lastLoginAt: '2026-07-29T05:00:00Z', failedLoginCount: 0, lockedUntil: null, tokenVersion: 1 }], page: { hasMore: false, nextCursor: null } }, requestId: 'e2e-admin-users' })
    if (url.pathname.endsWith('/admin/settings')) return json(route, { code: 'OK', message: 'success', data: { anonymousCommentsEnabled: false, reportReminderEnabled: true, reportReminderTime: 'SUN 20:00' }, requestId: 'e2e-admin-settings' })
    if (url.pathname.endsWith('/reports/101/comments')) {
      if (route.request().method() === 'POST') {
        const payload = route.request().postDataJSON() as { parentId?: string | null; content: string; anonymous?: boolean }
        return json(route, { code: 'OK', message: 'success', data: { id: payload.parentId ? 'comment-reply' : 'comment-root', reportId: '101', parentId: payload.parentId ?? null, author: activeSession.data.user, content: payload.content, anonymous: Boolean(payload.anonymous), authorReply: false, deleted: false, canDelete: true, createdAt: '2026-07-29T06:30:00Z', replies: [] }, requestId: 'e2e-comment-created' }, 201)
      }
      return json(route, { code: 'OK', message: 'success', data: { items: [], page: { hasMore: false, nextCursor: null }, total: 0, anonymousCommentsEnabled: false }, requestId: 'e2e-comments' })
    }
    if (url.pathname.endsWith('/reports/101/likers')) return json(route, { code: 'OK', message: 'success', data: { items: [author, { ...author, id: '8', name: '苏见月', department: { id: '2', code: 'PR', name: '宣传部' }, role: 'LEADER' }], page: { hasMore: false, nextCursor: null } }, requestId: 'e2e-likers' })
    if (url.pathname.endsWith('/reports/101/view-events')) {
      state.viewEvents += 1
      return json(route, { code: 'ACCEPTED', message: 'accepted', data: { counted: true, currentViewUv: 43 }, requestId: 'e2e-view' }, 202)
    }
    if (url.pathname.endsWith('/reports/101/like')) return json(route, { code: 'OK', message: 'success', data: { liked: true, likeCount: 19 }, requestId: 'e2e-like' })
    if (url.pathname.endsWith('/reports/101/favorite')) return json(route, { code: 'OK', message: 'success', data: { favorited: true, favoriteCount: 8, groupIds: [] }, requestId: 'e2e-favorite' })
    if (url.pathname.endsWith('/reports/101')) return json(route, { code: 'OK', message: 'success', data: userId === author.id ? reportDetail : { ...reportDetail, permissions: { canEdit: false, canDelete: false, canPin: false, canFeature: false, canDeleteComments: false } }, requestId: 'e2e-detail' })
    if (url.pathname.endsWith('/reports')) return json(route, { code: 'OK', message: 'success', data: { items: reports, page: { hasMore: false, nextCursor: null } }, requestId: 'e2e-reports' })
    return json(route, { code: 'OK', message: 'success', data: null, requestId: 'e2e-default' })
  })
  return state
}

async function expectNoHorizontalOverflow(page: Page) {
  const dimensions = await page.evaluate(() => ({ width: window.innerWidth, scrollWidth: document.documentElement.scrollWidth }))
  expect(dimensions.scrollWidth).toBeLessThanOrEqual(dimensions.width + 1)
}

test('authentication layout is stable on desktop and mobile', async ({ page }, testInfo) => {
  await unauthenticatedApi(page)
  await page.setViewportSize({ width: 1440, height: 1000 })
  await page.goto('/login')
  await expect(page.getByRole('heading', { name: '回到云上' })).toBeVisible()
  await page.waitForTimeout(850)
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('auth-desktop.png'), fullPage: true })

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await expect(page.getByRole('button', { name: /登录/ })).toBeVisible()
  await page.screenshot({ path: testInfo.outputPath('auth-mobile.png'), fullPage: true })
})

test('feed cards and navigation are stable on desktop and mobile', async ({ page }, testInfo) => {
  await authenticatedApi(page)
  await page.setViewportSize({ width: 1440, height: 1000 })
  await page.goto('/')
  await expect(page.getByRole('heading', { name: '本周云海 · Feed' })).toBeVisible()
  await expect(page.getByText(reports[0].title)).toBeVisible()
  await page.waitForTimeout(850)
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('feed-desktop.png'), fullPage: true })

  const featuredRequest = page.waitForRequest((request) => new URL(request.url()).searchParams.get('featuredOnly') === 'true')
  await page.getByRole('button', { name: /精华墙/ }).click()
  await featuredRequest
  await page.waitForTimeout(650)

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await expect(page.getByRole('navigation', { name: '移动端主导航' })).toBeVisible()
  await page.screenshot({ path: testInfo.outputPath('feed-mobile.png'), fullPage: true })
})

test('report detail remains readable on desktop and mobile', async ({ page }, testInfo) => {
  const apiState = await authenticatedApi(page, 'MEMBER', '99')
  await page.setViewportSize({ width: 1180, height: 900 })
  await page.goto('/reports/101')
  await expect(page.getByRole('heading', { name: reports[0].title })).toBeVisible()
  await page.waitForTimeout(850)
  await expect(page.getByRole('heading', { name: '本周进展' })).toBeVisible()
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('detail-desktop.png'), fullPage: true })

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await expect(page.getByRole('heading', { name: '评论 · 2' })).toBeVisible()
  await page.screenshot({ path: testInfo.outputPath('detail-mobile.png'), fullPage: true })
  await page.waitForTimeout(3200)
  expect(apiState.viewEvents).toBe(1)

  await page.getByRole('button', { name: /点赞成员/ }).click()
  await expect(page.getByRole('dialog', { name: '点赞成员' })).toBeVisible()
  await expect(page.getByText('苏见月', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: '关闭点赞成员列表' }).click()
  await expect(page.getByRole('dialog', { name: '点赞成员' })).toBeHidden()

  await page.getByRole('button', { name: '点赞，当前 18' }).click()
  await expect(page.getByRole('button', { name: '点赞，当前 19' })).toHaveAttribute('aria-pressed', 'true')
  await page.getByRole('button', { name: '收藏，当前 7' }).click()
  await expect(page.getByRole('dialog', { name: '归档到收藏分组' })).toBeVisible()
  await expect(page.getByText('技术踩坑')).toBeVisible()
  await page.getByRole('button', { name: '完成', exact: true }).click()

  await page.getByRole('textbox', { name: /给作者一点回应/ }).fill('这条联调经验很有帮助')
  await page.getByRole('button', { name: '发表', exact: true }).click()
  await expect(page.getByText('这条联调经验很有帮助')).toBeVisible()
  await page.getByRole('button', { name: '回复', exact: true }).click()
  await page.getByRole('textbox', { name: /写下你的回复/ }).fill('一级回复也已验证')
  await page.getByRole('button', { name: '发表', exact: true }).click()
  await expect(page.getByText('一级回复也已验证')).toBeVisible()
  await expect(page.getByRole('heading', { name: '评论 · 4' })).toBeVisible()
})

test('report editor switches cleanly between editing and preview', async ({ page }, testInfo) => {
  await authenticatedApi(page)
  await page.setViewportSize({ width: 1360, height: 1000 })
  await page.goto('/reports/new')
  await expect(page.getByRole('heading', { name: '写周报' })).toBeVisible()
  await expect(page.getByRole('complementary', { name: '实时预览' })).toBeVisible()
  await page.waitForTimeout(850)
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('editor-desktop.png'), fullPage: true })

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await page.getByRole('button', { name: '预览', exact: true }).click()
  await expect(page.getByRole('complementary', { name: '实时预览' })).toBeVisible()
  await expect(page.getByRole('textbox', { name: /标题/ })).toBeHidden()
  await page.getByRole('button', { name: '编辑', exact: true }).click()
  await expect(page.getByRole('textbox', { name: /标题/ })).toBeVisible()
  await page.screenshot({ path: testInfo.outputPath('editor-mobile.png'), fullPage: true })
})

test('member archive, notifications, and profile routes consume their contracts', async ({ page }) => {
  await authenticatedApi(page)
  await page.setViewportSize({ width: 1180, height: 900 })

  await page.goto('/favorites')
  await expect(page.getByRole('heading', { name: '我的收藏夹' })).toBeVisible()
  await expect(page.getByText(reports[0].title)).toBeVisible()

  await page.goto('/notifications')
  await expect(page.getByRole('heading', { name: '通知中心' })).toBeVisible()
  await expect(page.getByText('3 位成员点赞了你的周报')).toBeVisible()

  await page.goto('/profile')
  await expect(page.getByRole('heading', { name: '个人中心' })).toBeVisible()
  await expect(page.getByRole('heading', { name: '这学期，你在云上' })).toBeVisible()
  await expectNoHorizontalOverflow(page)
})

test('department dashboard renders for a leader session', async ({ page }, testInfo) => {
  await authenticatedApi(page, 'LEADER')
  await page.setViewportSize({ width: 1180, height: 900 })
  await page.goto('/dashboard')
  await expect(page.getByRole('heading', { name: '部门看板' })).toBeVisible()
  await expect(page.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '75')
  await expectNoHorizontalOverflow(page)
  await page.waitForTimeout(850)
  await page.screenshot({ path: testInfo.outputPath('dashboard-desktop.png'), fullPage: true })

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('dashboard-mobile.png'), fullPage: true })
})

test('admin can open responsive member and role management', async ({ page }, testInfo) => {
  await authenticatedApi(page, 'ADMIN')
  await page.setViewportSize({ width: 1280, height: 900 })
  await page.goto('/admin/members')
  await expect(page.getByRole('heading', { name: '成员与角色' })).toBeVisible()
  await expect(page.getByText('苏见月', { exact: true })).toBeVisible()
  await expectNoHorizontalOverflow(page)
  await page.waitForTimeout(850)
  await page.screenshot({ path: testInfo.outputPath('admin-members-desktop.png'), fullPage: true })

  await page.setViewportSize({ width: 375, height: 812 })
  await expectNoHorizontalOverflow(page)
  await page.screenshot({ path: testInfo.outputPath('admin-members-mobile.png'), fullPage: true })

  await page.goto('/admin/settings')
  await expect(page.getByRole('heading', { name: '系统设置' })).toBeVisible()
  await expect(page.getByLabel('提醒时刻')).toHaveValue('20:00')
  await expectNoHorizontalOverflow(page)
  await page.waitForTimeout(850)
  await page.screenshot({ path: testInfo.outputPath('admin-settings-mobile.png'), fullPage: true })
})

test('an expired protected request clears the shell and returns to login', async ({ page }) => {
  await authenticatedApi(page)
  await page.route('**/api/v1/favorites**', (route) => json(route, {
    code: 'AUTH_REQUIRED', message: '请先登录', data: null, requestId: 'e2e-expired',
  }, 401))
  await page.goto('/favorites')
  await expect(page.getByRole('heading', { name: '回到云上' })).toBeVisible()
  await expect(page).toHaveURL(/\/login\?redirect=\/favorites$/)
  await expect(page.getByText('登录已过期，请重新登录')).toBeVisible()
})

test('leaving the editor persists the latest draft before navigation', async ({ page }) => {
  await authenticatedApi(page)
  await page.setViewportSize({ width: 1180, height: 900 })
  await page.goto('/reports/new')
  await expect(page.getByRole('heading', { name: '写周报' })).toBeVisible()
  await page.getByRole('textbox', { name: /标题/ }).fill('离开页面前也不会丢失的草稿')
  page.once('dialog', (dialog) => dialog.accept())
  await page.getByRole('link', { name: '信息流' }).click()
  await expect(page.getByRole('heading', { name: '本周云海 · Feed' })).toBeVisible()

  await page.goto('/reports/new')
  await expect(page.getByText('发现一份未完成草稿')).toBeVisible()
  await page.getByRole('button', { name: '恢复', exact: true }).click()
  await expect(page.getByRole('textbox', { name: /标题/ })).toHaveValue('离开页面前也不会丢失的草稿')
})

test('an edit conflict preserves local work before loading the latest version', async ({ page }) => {
  await authenticatedApi(page)
  await page.route('**/api/v1/reports/101', (route) => {
    if (route.request().method() !== 'PATCH') return route.fallback()
    return json(route, {
      code: 'VERSION_CONFLICT', message: '周报已被其他页面修改', data: null, requestId: 'e2e-conflict',
    }, 409)
  })
  await page.setViewportSize({ width: 1180, height: 900 })
  await page.goto('/reports/101/edit')
  await expect(page.getByRole('heading', { name: '编辑周报' })).toBeVisible()
  await page.getByRole('textbox', { name: /标题/ }).fill('本地尚未提交的新标题')
  await page.getByRole('button', { name: '保存修改' }).click()
  await expect(page.locator('.submit-error')).toContainText('当前内容已保存为本地草稿')
  await page.getByRole('button', { name: '加载最新版', exact: true }).click()
  await expect(page.getByText('发现一份未完成草稿')).toBeVisible()
  await page.getByRole('button', { name: '恢复', exact: true }).click()
  await expect(page.getByRole('textbox', { name: /标题/ })).toHaveValue('本地尚未提交的新标题')
})

test('a failed optimistic like restores its prior state', async ({ page }) => {
  await authenticatedApi(page, 'MEMBER', '99')
  await page.route('**/api/v1/reports/101/like', (route) => json(route, {
    code: 'SERVICE_UNAVAILABLE', message: '点赞服务暂时不可用', data: null, requestId: 'e2e-like-failed',
  }, 503))
  await page.goto('/reports/101')
  const like = page.getByRole('button', { name: '点赞，当前 18' })
  await like.click()
  await expect(like).toHaveAttribute('aria-pressed', 'false')
  await expect(page.getByText('点赞服务暂时不可用')).toBeVisible()
})

test('reduced motion removes card transforms and long animations', async ({ page }) => {
  await page.emulateMedia({ reducedMotion: 'reduce' })
  await authenticatedApi(page)
  await page.goto('/')
  const card = page.locator('.report-card').first()
  await expect(card).toBeVisible()
  const motion = await card.evaluate((element) => {
    const style = getComputedStyle(element)
    return { animationDuration: style.animationDuration, transform: style.transform, filter: style.filter }
  })
  expect(motion.animationDuration).toBe('0.12s')
  expect(motion.transform).toBe('none')
  expect(motion.filter).toBe('none')
})
