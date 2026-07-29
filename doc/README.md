# 云上周报开发文档索引

本目录是 NJUPT SACC「云上周报」v1.0 的研发交付说明，设计依据为仓库根目录的 `require.md` 与 `origin.html`。

| 文件 | 用途 |
| --- | --- |
| [开发设计文档](./开发设计文档.md) | 总体架构、技术栈、模块边界、核心流程、安全、部署、测试与实施计划 |
| [`../API/openapi.yaml`](../API/openapi.yaml) | OpenAPI 3.0.3 接口定义，可直接导入 Apifox |
| [`../API/README.md`](../API/README.md) | Apifox 导入、环境变量、Cookie/CSRF 调试说明 |
| [`../sql/001_init.sql`](../sql/001_init.sql) | PostgreSQL 16+ 初始化脚本 |
| [`../sql/README.md`](../sql/README.md) | 脚本执行、迁移和初始化管理员说明 |

## 统一约定

- 产品需求编号以 `require.md` 为准；开发验收必须能回溯到对应的 `F-*` 编号。
- API 前缀为 `/api/v1`，时间使用 ISO 8601，服务端与数据库统一存 UTC，界面按 `Asia/Shanghai` 展示。
- 业务 ID 在 API 中使用十进制字符串，避免 JavaScript 大整数精度问题。
- 数据库是业务事实来源；Redis 中的浏览量、限流、缓存与队列数据都必须可丢失重建。
- 生产环境必须同源部署并强制 HTTPS，JWT 只放在 `HttpOnly` Cookie，不写入 `localStorage`、`sessionStorage` 或前端日志。

## 需求冲突的落地解释

1. 原型演示数据中曾出现“10 位学号”的提示，但需求 `F-AUTH-01` 明确要求 9 位字母或数字；开发与 API 统一按 9 位校验。
2. 简版模型中的 `viewed_date` 只能做到自然日去重，无法满足 `F-VIEW-03` 的滚动 24 小时。本设计改为 Redis 24 小时去重键，并在 PostgreSQL 保存最近计数时间和浏览事件。
3. 注册页面即使展示角色选择，服务端也忽略非 `MEMBER` 值；新注册账号固定为干事，只有主席团管理员可提升角色。
4. “仅自己可见”周报可以发布和保存，但不进入部门提交率分子，也不出现在其他用户的信息流、互动入口或统计明细中。
