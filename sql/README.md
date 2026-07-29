# 数据库脚本说明

## 环境

- PostgreSQL 16 或更高版本。
- 执行账号需具备创建 schema 和扩展的权限。
- `001_init.sql` 会启用 `pg_trgm` 与 `pgcrypto`，并创建 `sacc_weekly` schema。

## 初始化

```bash
psql -v ON_ERROR_STOP=1 -d sacc_weekly -f sql/001_init.sql
```

应用连接需将默认 schema 设置为 `sacc_weekly`，例如 JDBC URL：

```text
jdbc:postgresql://localhost:5432/sacc_weekly?currentSchema=sacc_weekly
```

脚本可重复执行扩展和 schema 创建，但表结构本身按一次性基线设计。已初始化的数据库不得重复执行；后续变更应新增 Flyway 版本脚本，例如 `V2__add_xxx.sql`，禁止直接修改已上线的基线。

## 首个管理员

初始化脚本不会写入默认密码或演示账号。应用实现后应提供一次性 bootstrap 命令，从 Secret/交互式输入读取学号、姓名和密码，使用 bcrypt（cost ≥ 10）生成哈希，并在一个事务中：

1. 创建 `users` 记录，角色为 `ADMIN`、状态为 `ACTIVE`；
2. 由用户变更触发器自动写入 `user_membership_history`；
3. 写入 `audit_logs`，动作记为 `BOOTSTRAP_ADMIN`；
4. 检测到已存在 ADMIN 后永久拒绝再次 bootstrap。

不要在 SQL 文件、命令行历史或 Git 中保存管理员明文密码及 bcrypt 哈希。普通用户通过注册接口创建，角色固定为 `MEMBER`。

## 迁移与备份

- 上线前先备份，再执行 Flyway migrate，再发布依赖新字段的应用。
- 结构调整遵循 expand → migrate → contract；删除列和改类型不得与应用发布放在同一步。
- 每日全量备份至少保留 14 天，并定期在隔离环境验证恢复。
- `reports` 中四个计数字段是冗余值：点赞/评论/收藏由触发器同步维护，浏览量由事件函数维护；仍建议每日从关系/事件表做校准并告警差异。

## 浏览事件函数

- Redis Stream 消费者调用 `apply_report_view_event(...)`，以 `event_id` 保证至少一次投递不会重复计数。
- Redis 不可用时，应用先完成周报可见性校验，再调用 `record_report_view_fallback(...)`；该函数用数据库行锁实现滚动 24 小时去重。
- 两个函数都只负责计数一致性，不替代 API 层的鉴权与资源可见性判断。
