# 数据库脚本说明

## 环境

- MySQL 8.4 LTS，存储引擎使用 InnoDB。
- 数据库字符集为 `utf8mb4`，排序规则为 `utf8mb4_0900_ai_ci`。
- 服务端与连接会话时区必须为 UTC；应用展示时再转换为 `Asia/Shanghai`。
- MySQL 启动参数固定 `ngram_token_size=2`，用于中文标题和正文全文检索。该变量不能只在连接级临时修改。

## 初始化

使用具备创建数据库、表、触发器和存储过程权限的账号执行：

```bash
mysql --show-warnings --default-character-set=utf8mb4 \
  -h 127.0.0.1 -P 3306 -u root -p < sql/001_init.sql
```

应用 JDBC URL 示例：

```text
jdbc:mysql://localhost:3306/sacc_weekly?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC
```

`001_init.sql` 是一次性基线。MySQL DDL 会隐式提交，不能依赖外层事务整体回滚；应先在空库验证，执行失败时删除该测试库后重跑。已上线数据库的后续变更必须新增 Flyway 脚本，例如 `V2__add_xxx.sql`，禁止修改已应用的基线。

## 中文搜索

`reports` 使用以下列集合建立 InnoDB `ngram` 全文索引：标题、本周进展、问题、计划、想法。查询时必须使用同一列集合：

```sql
SELECT id, title
FROM reports
WHERE status = 'PUBLISHED'
  AND MATCH(title, body_progress, body_problem, body_plan, body_idea)
      AGAINST (? IN BOOLEAN MODE);
```

分词大小变更后必须重建全文索引。不要退化为对全部正文执行无前缀 `%LIKE%`。

## 阿里云 OSS

数据库只保存 `oss_region`、`oss_bucket`、`object_key` 和文件元数据，不保存 AccessKey 或签名 URL。OSS Bucket 必须为私有，应用使用 RAM 角色/STS 临时凭证，并只授予目标 Bucket 指定前缀所需的 `PutObject`、`GetObject`、`DeleteObject` 权限。

- 临时文件写入 `temp/{userId}/{randomKey}`，OSS 生命周期规则 24 小时后删除。
- 正式文件写入 `reports/{year}/{week}/{randomKey}`，开启服务端加密和版本控制。
- 绑定周报时先把临时对象复制到正式前缀，再在数据库事务中更新 `object_key` 并插入 `report_attachments`；插入触发器会把状态从 `TEMP` 改为 `BOUND`。事务提交后删除旧临时对象，失败遗留对象由清理任务回收。
- 读取图片时先鉴权，再生成建议 5 分钟有效的签名 URL；签名 URL 不写库、不写日志。
- 物理清理周报前，先删除 OSS 对象和附件关联，再删除数据库记录。InnoDB 外键级联不会触发子表 DELETE trigger，不能依赖级联自动回收 OSS 对象。

## 首个管理员

初始化脚本不会写入默认密码或演示账号。应用实现后应提供一次性 bootstrap 命令，从 Secret/交互式输入读取学号、姓名和密码，使用 bcrypt（cost ≥ 10）生成哈希，并在一个事务中：

1. 创建 `users` 记录，角色为 `ADMIN`、状态为 `ACTIVE`；
2. 由用户变更触发器自动写入 `user_membership_history`；
3. 写入 `audit_logs`，动作记为 `BOOTSTRAP_ADMIN`；
4. 检测到已存在 ADMIN 后永久拒绝再次 bootstrap。

不要在 SQL 文件、命令行历史或 Git 中保存管理员明文密码及 bcrypt 哈希。普通用户通过注册接口创建，角色固定为 `MEMBER`。

## 浏览事件过程

- Redis Stream 消费者调用 `sp_apply_report_view_event(..., OUT counted)`，以 `event_id` 保证至少一次投递不会重复计数。
- Redis 不可用时，应用先完成周报可见性校验，再调用 `sp_record_report_view_fallback(..., OUT counted)`；该过程用 InnoDB 行锁实现滚动 24 小时去重。
- 两个过程自行管理单事件事务，不要在已有业务事务中嵌套调用。
- 过程只负责计数一致性，不替代 API 层的鉴权与资源可见性判断。

## 迁移与备份

- 上线前先备份，再执行 Flyway migrate，再发布依赖新字段的应用。
- 结构调整遵循 expand → migrate → contract；删除列和改类型不得与应用发布放在同一步。
- 每日全量备份并持续归档 binlog，至少保留 14 天，定期做时间点恢复演练。
- `reports` 中四个计数字段是冗余值：点赞、评论、收藏由触发器维护，浏览量由事件过程维护；仍需每日从关系/事件表校准并告警差异。
