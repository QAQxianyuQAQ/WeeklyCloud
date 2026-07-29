# NJUPT SACC 周报系统后端

Java 17、Spring Boot 3.5、Spring Security、MyBatis、MySQL 8.4、Redis 和 Flyway 实现的三层单体应用。系统只有一个可部署的 Spring Boot 进程，不依赖注册中心、API 网关或服务间 RPC；业务调用按 `Controller -> Service -> Mapper` 解耦。接口以仓库根目录的 [`API/openapi.yaml`](../API/openapi.yaml) 为准，全部接口使用 `/api/v1` 前缀。

## 本地启动

要求：JDK 17+、Maven 3.6.3+，以及 Docker Compose（用于 MySQL 和 Redis）。

```bash
cd backend
docker compose up -d
mvn spring-boot:run
```

默认监听 `http://localhost:8080`，健康检查为：

```bash
curl http://localhost:8080/actuator/health
```

首次启动时 Flyway 自动执行 `src/main/resources/db/migration/V1__init.sql`。本地上传图片写入 `backend/data/media`，该目录不会提交到 Git。

## 接口调试

登录和注册成功后，服务端写入 `sacc_access`、`sacc_refresh` 和 `sacc_csrf` Cookie。除登录、注册、找回/重置密码外，所有写请求必须同时：

- 携带登录 Cookie；
- 将 `sacc_csrf` Cookie 的值放入 `X-CSRF-Token` 请求头。

服务端不再校验请求的 IP、`Origin` 或 `Referer` 白名单，CORS 接受任意来源。登录后的写请求仍由双提交 CSRF Token 保护；若部署环境需要限制来源，应在 Nginx、API 网关或防火墙层配置。

可将 [`API/openapi.yaml`](../API/openapi.yaml) 导入 Apifox，具体流程见 [`API/README.md`](../API/README.md)。

注册账号默认为普通成员。如需初始化首个管理员，在注册后执行：

```sql
UPDATE users
SET role = 'ADMIN', token_version = token_version + 1
WHERE student_no = 'BXXXXXXXX';
```

更新后重新登录。数据库触发器会同步记录成员身份变更历史。

## 配置

本地配置有安全的开发默认值，见 `src/main/resources/application.yml`。生产环境使用：

```bash
java -jar target/sacc-weekly-backend-1.0.0.jar --spring.profiles.active=production
```

生产 profile 要求注入以下变量：

| 变量 | 用途 |
| --- | --- |
| `DB_URL`、`DB_USERNAME`、`DB_PASSWORD` | MySQL 8.4 连接 |
| `REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD` | Redis 连接 |
| `APP_BASE_URL` | 系统对外地址 |
| `JWT_PRIVATE_KEY`、`JWT_PUBLIC_KEY` | RS256 PKCS#8 私钥和 X.509 公钥 |
| `ALIYUN_OSS_ENDPOINT`、`ALIYUN_OSS_REGION`、`ALIYUN_OSS_BUCKET` | 私有 OSS Bucket |
| `ALIYUN_OSS_RAM_ROLE` | ECS/容器实例 RAM 角色名称 |
| `SMTP_HOST`、`SMTP_PORT`、`SMTP_USERNAME`、`SMTP_PASSWORD` | 密码重置邮件服务 |
| `SMTP_SSL`、`SMTP_STARTTLS`、`MAIL_FROM` | SMTP 加密方式和发件人 |

生产 Cookie 固定启用 `Secure`。OSS 对象使用 RAM 角色临时凭证访问，读取接口先检查周报可见性，再返回 5 分钟有效的签名 URL。静态 `ALIYUN_OSS_ACCESS_KEY_ID/SECRET` 只保留给隔离的开发环境，生产 profile 会忽略它们。

找回密码令牌仅以 SHA-256 摘要写入数据库；事务提交后由 SMTP 发送 30 分钟有效的重置链接，原始令牌不会写入日志。本地环境默认关闭邮件发送。

密码安全由 Spring Security 提供的 `PasswordEncoder` 完成，当前实现为 BCrypt（cost 12）。这是不可逆散列而不是可解密密文。JWT 使用 Nimbus JOSE JWT 生成并由 RS256 非对称签名，Spring Security 过滤链负责校验和鉴权；JWT 本身未加密，不能写入密码等敏感内容。refresh token 和密码重置 token 在数据库中只保存 SHA-256 摘要。

## 构建与测试

```bash
mvn clean verify
```

测试覆盖输入清理、周报自然周与正文规则、JWT 声明，以及所有 MyBatis XML 映射文件的解析。MyBatis Mapper 统一位于 `mapper` 包，复杂动态 SQL 位于 `src/main/resources/mapper`，数据库结构由 Flyway 管理。

## 源码布局

```text
src/main/java/com/QAQxianyuQAQ/www/
  controller/     HTTP 接口、参数接收与响应封装
  service/        业务规则、权限判断与事务边界
  mapper/         MyBatis 数据访问接口
  entity/         数据库实体和查询结果模型
  dto/            请求与响应数据对象
  storage/        本地存储和阿里云 OSS 实现
  security/       JWT Cookie、BCrypt、CSRF 和权限链路
  config/         应用配置绑定
  common/         通用响应结构
  exception/      业务异常和全局异常处理
  filter/         请求过滤器
  util/           无状态通用工具
```
