# Apifox 接口导入说明

`openapi.yaml` 使用 OpenAPI 3.0.3，可直接导入 Apifox。

## 导入

1. 在 Apifox 中选择“项目设置 → 导入数据 → OpenAPI/Swagger”。
2. 选择本目录下的 `openapi.yaml`，导入模式建议选“智能合并”。
3. 新建本地环境，将前置 URL 设置为 `http://localhost:8080/api/v1`；测试/生产环境必须使用 HTTPS。
4. 登录成功后让 Apifox 自动保存响应中的 Cookie。写接口还需把 `sacc_csrf` Cookie 的值放入 `X-CSRF-Token` Header。

## 调试约定

- JWT 不在响应 JSON 中返回，只通过 `Set-Cookie` 写入 `sacc_access` 和 `sacc_refresh`。
- 浏览器生产环境要求 `Secure` Cookie。本地纯 HTTP 调试由后端 `local` profile 去掉 `Secure`，不得把该配置带到测试或生产环境。
- 服务端不限制请求 IP、`Origin` 或 `Referer`，登录/注册无需 CSRF Header。登录后所有 POST/PUT/PATCH/DELETE 请求仍要发送 `X-CSRF-Token`。
- API 中 ID 类型为字符串，例如 `"123"`；数据库实际使用 `BIGINT`。
- 可重复提交的点赞、收藏和分组操作使用 PUT/DELETE；创建评论和上传图片建议发送唯一 `Idempotency-Key`。
- 图片上传由后端完成校验、压缩并写入私有阿里云 OSS。`Media.url` 指向系统鉴权接口；读取时会返回 302 到短时 OSS 签名 URL，Apifox 调试时可开启“自动跟随重定向”。

## 推荐环境变量

| 变量 | 本地示例 |
| --- | --- |
| `baseUrl` | `http://localhost:8080/api/v1` |
| `csrfToken` | 登录响应 Cookie `sacc_csrf` 的值 |
| `reportId` | 已创建周报 ID |
| `commentId` | 已创建评论 ID |
| `groupId` | 已创建收藏分组 ID |

导入后应执行一次接口契约冒烟：登录 → 获取会话 → 创建周报 → 获取详情 → 点赞 → 评论 → 收藏 → 取消收藏 → 退出。
