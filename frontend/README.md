# 云上周报 Frontend

南京邮电大学计软网安学院院科协周报系统前端。技术栈为 Vue 3、TypeScript、Vite、Pinia、TanStack Query、Axios 与 Dexie。

## 本地运行

要求 Node.js 20.19+ 或 22.12+。

```bash
npm install
cp .env.example .env.local
npm run dev
```

默认地址为 `http://localhost:5173`，开发服务器会把 `/api` 代理到 `http://localhost:8080`。部署到其他域名时可通过 `VITE_API_BASE_URL` 指定 API 前缀。

## 验证

```bash
npm test
npm run typecheck
npm run build
npm run test:e2e
```

端到端用例会拦截 API 并只使用测试夹具；生产运行时代码不包含模拟周报或统计数据。

## 鉴权约定

- access token 与 refresh token 仅通过 HttpOnly Cookie 传输。
- Axios 对所有请求启用 `withCredentials`，写请求从 `sacc_csrf` Cookie 注入 `X-CSRF-Token`。
- 收到 401 时客户端合并并发刷新请求，刷新成功后只重放原请求一次。
- IndexedDB 草稿按用户与自然周隔离，退出登录时清理当前用户草稿。

后端 CORS 接受任意来源，不要求配置固定 IP 或 `Origin` 白名单；跨地址部署时仍须使用 HTTPS，并保留 Axios 的 Cookie 和 CSRF Header 行为。

## 联调说明

当前 OpenAPI 要求注册请求提交 `departmentId`，但部门列表 `/departments` 又要求先登录。注册页因此使用与系统初始化数据一致的五个部门作为未登录兜底，并在接口可访问时用服务端列表替换。后端若调整部门 ID 或开放匿名部门元数据接口，应同步移除该兜底。
