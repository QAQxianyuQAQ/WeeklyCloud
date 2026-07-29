-- NJUPT SACC 云上周报 MySQL 8.4 LTS 初始化基线
-- 所有业务时间以 UTC 写入 DATETIME(6)，应用按 Asia/Shanghai 展示。
-- 图片文件存储于私有阿里云 OSS Bucket，数据库只保存稳定对象定位信息。
-- 本脚本不创建默认管理员，不写入任何明文密码、AccessKey 或 token。

SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET SESSION time_zone = '+00:00';
SET SESSION sql_mode =
    'STRICT_TRANS_TABLES,NO_ENGINE_SUBSTITUTION,ONLY_FULL_GROUP_BY';

CREATE DATABASE IF NOT EXISTS sacc_weekly
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;
USE sacc_weekly;

CREATE TABLE departments (
    id              SMALLINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code            VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name            VARCHAR(30) NOT NULL,
    sort_order      SMALLINT NOT NULL DEFAULT 0,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                    ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_departments_code (code),
    UNIQUE KEY uq_departments_name (name),
    CONSTRAINT ck_departments_code
        CHECK (code IN ('TECH', 'PR', 'ACADEMIC', 'OUTREACH', 'OFFICE'))
) ENGINE=InnoDB COMMENT='院科协部门';

INSERT INTO departments (id, code, name, sort_order) VALUES
    (1, 'TECH',     '技术部', 10),
    (2, 'PR',       '宣传部', 20),
    (3, 'ACADEMIC', '学术部', 30),
    (4, 'OUTREACH', '外联部', 40),
    (5, 'OFFICE',   '办公室', 50) AS new
ON DUPLICATE KEY UPDATE
    code = new.code,
    name = new.name,
    sort_order = new.sort_order;

CREATE TABLE users (
    id                      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    student_no              VARCHAR(9) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name                    VARCHAR(30) NOT NULL,
    school_email            VARCHAR(254),
    school_email_normalized VARCHAR(254)
                            GENERATED ALWAYS AS (LOWER(school_email)) STORED,
    department_id           SMALLINT UNSIGNED NOT NULL,
    role                    VARCHAR(10) NOT NULL DEFAULT 'MEMBER',
    status                  VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
    password_hash           VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    bio                     VARCHAR(200),
    avatar_media_id         BIGINT UNSIGNED,
    failed_login_count      TINYINT UNSIGNED NOT NULL DEFAULT 0,
    locked_until            DATETIME(6),
    token_version           INT UNSIGNED NOT NULL DEFAULT 0,
    password_changed_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_login_at           DATETIME(6),
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                            ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_student_no (student_no),
    UNIQUE KEY uq_users_school_email (school_email_normalized),
    KEY ix_users_department_status (department_id, status, id),
    KEY ix_users_role_status (role, status, id),
    CONSTRAINT fk_users_department
        FOREIGN KEY (department_id) REFERENCES departments(id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT ck_users_student_no CHECK (
        student_no REGEXP '^[A-Z0-9]{9}$'
    ),
    CONSTRAINT ck_users_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 2 AND 30),
    CONSTRAINT ck_users_role CHECK (role IN ('MEMBER', 'LEADER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('PENDING', 'ACTIVE', 'DISABLED')),
    CONSTRAINT ck_users_password_hash
        CHECK (CHAR_LENGTH(password_hash) BETWEEN 50 AND 100),
    CONSTRAINT ck_users_failed_login_count CHECK (failed_login_count <= 5)
) ENGINE=InnoDB COMMENT='成员账号；student_no 由应用转为大写后写入';

CREATE TABLE user_membership_history (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id         BIGINT UNSIGNED NOT NULL,
    department_id   SMALLINT UNSIGNED NOT NULL,
    role            VARCHAR(10) NOT NULL,
    status          VARCHAR(10) NOT NULL,
    valid_from      DATETIME(6) NOT NULL,
    valid_to        DATETIME(6),
    current_marker  TINYINT
                    GENERATED ALWAYS AS (IF(valid_to IS NULL, 1, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_membership_current_user (user_id, current_marker),
    KEY ix_membership_department_range (department_id, valid_from, valid_to),
    CONSTRAINT fk_membership_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_membership_department
        FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
    CONSTRAINT ck_membership_role CHECK (role IN ('MEMBER', 'LEADER', 'ADMIN')),
    CONSTRAINT ck_membership_status CHECK (status IN ('PENDING', 'ACTIVE', 'DISABLED')),
    CONSTRAINT ck_membership_range CHECK (valid_to IS NULL OR valid_to > valid_from)
) ENGINE=InnoDB COMMENT='部门、角色和状态历史，用于历史提交率口径';

CREATE TABLE auth_refresh_tokens (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id             BIGINT UNSIGNED NOT NULL,
    family_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_hash          CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    remember_me         BOOLEAN NOT NULL DEFAULT FALSE,
    issued_at           DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at          DATETIME(6) NOT NULL,
    last_used_at        DATETIME(6),
    revoked_at          DATETIME(6),
    revoke_reason       VARCHAR(40),
    replaced_by_id      BIGINT UNSIGNED,
    user_agent_hash     CHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    issued_ip           VARBINARY(16) COMMENT 'INET6_ATON 结果',
    PRIMARY KEY (id),
    UNIQUE KEY uq_refresh_token_hash (token_hash),
    KEY ix_refresh_tokens_user_active (user_id, revoked_at, expires_at),
    KEY ix_refresh_tokens_family (family_id, issued_at),
    KEY ix_refresh_tokens_replaced_by (replaced_by_id),
    CONSTRAINT fk_refresh_token_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_token_replacement
        FOREIGN KEY (replaced_by_id) REFERENCES auth_refresh_tokens(id) ON DELETE SET NULL,
    CONSTRAINT ck_refresh_expiry CHECK (expires_at > issued_at),
    CONSTRAINT ck_refresh_revocation CHECK (
        (revoked_at IS NULL AND revoke_reason IS NULL)
        OR (revoked_at IS NOT NULL AND revoke_reason IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='只保存 refresh token SHA-256 哈希';

CREATE TABLE password_reset_tokens (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id         BIGINT UNSIGNED NOT NULL,
    token_hash      CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    requested_ip    VARBINARY(16) COMMENT 'INET6_ATON 结果',
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at      DATETIME(6) NOT NULL,
    used_at         DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_password_reset_hash (token_hash),
    KEY ix_password_reset_user_active (user_id, used_at, expires_at),
    CONSTRAINT fk_password_reset_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_password_reset_expiry CHECK (expires_at > created_at),
    CONSTRAINT ck_password_reset_used CHECK (used_at IS NULL OR used_at >= created_at)
) ENGINE=InnoDB COMMENT='一次性密码重置令牌哈希';

CREATE TABLE reports (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    author_id           BIGINT UNSIGNED NOT NULL,
    department_id       SMALLINT UNSIGNED NOT NULL,
    week_year           SMALLINT UNSIGNED NOT NULL,
    week_no             TINYINT UNSIGNED NOT NULL,
    week_start          DATE NOT NULL,
    week_end            DATE NOT NULL,
    title               VARCHAR(40) NOT NULL,
    body_progress       TEXT NOT NULL,
    body_problem        TEXT NOT NULL,
    no_block            BOOLEAN NOT NULL DEFAULT FALSE,
    body_plan           TEXT NOT NULL,
    body_idea           TEXT NOT NULL,
    visibility          VARCHAR(12) NOT NULL,
    status              VARCHAR(12) NOT NULL DEFAULT 'PUBLISHED',
    active_marker       TINYINT
                        GENERATED ALWAYS AS (
                            IF(status = 'PUBLISHED', 1, NULL)
                        ) STORED,
    view_uv             BIGINT UNSIGNED NOT NULL DEFAULT 0,
    like_count          BIGINT UNSIGNED NOT NULL DEFAULT 0,
    comment_count       BIGINT UNSIGNED NOT NULL DEFAULT 0,
    favorite_count      BIGINT UNSIGNED NOT NULL DEFAULT 0,
    pinned_at           DATETIME(6),
    pinned_by           BIGINT UNSIGNED,
    featured_at         DATETIME(6),
    featured_by         BIGINT UNSIGNED,
    published_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    edited_at           DATETIME(6),
    edit_count          INT UNSIGNED NOT NULL DEFAULT 0,
    deleted_at          DATETIME(6),
    deleted_by          BIGINT UNSIGNED,
    purge_after         DATETIME(6),
    version             INT UNSIGNED NOT NULL DEFAULT 0,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_reports_author_week_active
        (author_id, week_year, week_no, active_marker),
    KEY ix_reports_feed_latest (status, published_at DESC, id DESC),
    KEY ix_reports_feed_department
        (status, department_id, published_at DESC, id DESC),
    KEY ix_reports_period_department
        (status, week_year, week_no, department_id, visibility),
    KEY ix_reports_author_period (author_id, week_year DESC, week_no DESC),
    KEY ix_reports_featured (status, featured_at DESC, id DESC),
    KEY ix_reports_purge (status, purge_after),
    KEY ix_reports_pinned_by (pinned_by),
    KEY ix_reports_featured_by (featured_by),
    KEY ix_reports_deleted_by (deleted_by),
    FULLTEXT KEY ft_reports_search
        (title, body_progress, body_problem, body_plan, body_idea) WITH PARSER ngram,
    CONSTRAINT fk_reports_author
        FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_reports_department
        FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
    CONSTRAINT fk_reports_pinned_by
        FOREIGN KEY (pinned_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_reports_featured_by
        FOREIGN KEY (featured_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_reports_deleted_by
        FOREIGN KEY (deleted_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT ck_reports_week_year CHECK (week_year BETWEEN 2020 AND 2100),
    CONSTRAINT ck_reports_week_no CHECK (week_no BETWEEN 1 AND 53),
    CONSTRAINT ck_reports_week_dates CHECK (
        WEEKDAY(week_start) = 0
        AND week_end = DATE_ADD(week_start, INTERVAL 6 DAY)
        AND FLOOR(YEARWEEK(week_start, 3) / 100) = week_year
        AND MOD(YEARWEEK(week_start, 3), 100) = week_no
    ),
    CONSTRAINT ck_reports_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 40),
    CONSTRAINT ck_reports_progress CHECK (CHAR_LENGTH(TRIM(body_progress)) > 0),
    CONSTRAINT ck_reports_plan CHECK (CHAR_LENGTH(TRIM(body_plan)) > 0),
    CONSTRAINT ck_reports_problem CHECK (
        CHAR_LENGTH(TRIM(body_problem)) > 0 OR no_block = TRUE
    ),
    CONSTRAINT ck_reports_body_length CHECK (
        CHAR_LENGTH(body_progress) + CHAR_LENGTH(body_problem)
        + CHAR_LENGTH(body_plan) + CHAR_LENGTH(body_idea) BETWEEN 50 AND 5000
    ),
    CONSTRAINT ck_reports_visibility CHECK (
        visibility IN ('ALL', 'DEPARTMENT', 'PRIVATE')
    ),
    CONSTRAINT ck_reports_status CHECK (status IN ('PUBLISHED', 'DELETED')),
    CONSTRAINT ck_reports_delete_state CHECK (
        (status = 'PUBLISHED' AND deleted_at IS NULL AND purge_after IS NULL)
        OR
        (status = 'DELETED' AND deleted_at IS NOT NULL AND purge_after IS NOT NULL
         AND purge_after >= DATE_ADD(deleted_at, INTERVAL 30 DAY))
    ),
    CONSTRAINT ck_reports_pin_pair CHECK (
        (pinned_at IS NULL AND pinned_by IS NULL)
        OR (pinned_at IS NOT NULL AND pinned_by IS NOT NULL)
    ),
    CONSTRAINT ck_reports_feature_pair CHECK (
        (featured_at IS NULL AND featured_by IS NULL)
        OR (featured_at IS NOT NULL AND featured_by IS NOT NULL)
    ),
    CONSTRAINT ck_reports_edit CHECK (
        (edited_at IS NOT NULL OR edit_count = 0)
    )
) ENGINE=InnoDB COMMENT='周报主表；关系表和事件表是计数事实来源';

CREATE TABLE report_revisions (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    report_id           BIGINT UNSIGNED NOT NULL,
    editor_id           BIGINT UNSIGNED NOT NULL,
    source_version      INT UNSIGNED NOT NULL,
    title               VARCHAR(40) NOT NULL,
    body_progress       TEXT NOT NULL,
    body_problem        TEXT NOT NULL,
    no_block            BOOLEAN NOT NULL,
    body_plan           TEXT NOT NULL,
    body_idea           TEXT NOT NULL,
    visibility          VARCHAR(12) NOT NULL,
    department_id       SMALLINT UNSIGNED NOT NULL,
    tags_snapshot       JSON NOT NULL DEFAULT (JSON_ARRAY()),
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_report_revisions_version (report_id, source_version),
    KEY ix_report_revisions_report_created (report_id, created_at DESC),
    KEY ix_report_revisions_editor (editor_id),
    KEY ix_report_revisions_department (department_id),
    CONSTRAINT fk_report_revision_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_report_revision_editor
        FOREIGN KEY (editor_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_report_revision_department
        FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
    CONSTRAINT ck_report_revision_visibility CHECK (
        visibility IN ('ALL', 'DEPARTMENT', 'PRIVATE')
    ),
    CONSTRAINT ck_report_revision_tags CHECK (JSON_TYPE(tags_snapshot) = 'ARRAY')
) ENGINE=InnoDB COMMENT='编辑前版本快照';

CREATE TABLE tags (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name            VARCHAR(20) NOT NULL,
    normalized_name VARCHAR(20) NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_tags_normalized_name (normalized_name),
    CONSTRAINT ck_tags_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 20),
    CONSTRAINT ck_tags_normalized CHECK (
        CHAR_LENGTH(TRIM(normalized_name)) BETWEEN 1 AND 20
    )
) ENGINE=InnoDB COMMENT='周报标签';

CREATE TABLE report_tags (
    report_id   BIGINT UNSIGNED NOT NULL,
    tag_id      BIGINT UNSIGNED NOT NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_id, tag_id),
    KEY ix_report_tags_tag_report (tag_id, report_id),
    CONSTRAINT fk_report_tags_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_report_tags_tag
        FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE RESTRICT
) ENGINE=InnoDB COMMENT='周报与标签关联；触发器限制每篇最多 8 个';

CREATE TABLE media_assets (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    owner_id            BIGINT UNSIGNED NOT NULL,
    storage_provider    VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin
                        NOT NULL DEFAULT 'ALIYUN_OSS',
    oss_region          VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    oss_bucket          VARCHAR(63) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    object_key          VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    original_name       VARCHAR(255),
    mime_type           VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    size_bytes          BIGINT UNSIGNED NOT NULL,
    width               INT UNSIGNED NOT NULL,
    height              INT UNSIGNED NOT NULL,
    sha256              CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status              VARCHAR(10) NOT NULL DEFAULT 'TEMP',
    expires_at          DATETIME(6),
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_media_oss_object (oss_bucket, object_key),
    KEY ix_media_owner_created (owner_id, created_at DESC),
    KEY ix_media_temp_expiry (status, expires_at),
    CONSTRAINT fk_media_owner
        FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT ck_media_provider CHECK (storage_provider = 'ALIYUN_OSS'),
    CONSTRAINT ck_media_mime CHECK (
        mime_type IN ('image/jpeg', 'image/png', 'image/webp')
    ),
    CONSTRAINT ck_media_size CHECK (size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT ck_media_dimensions CHECK (
        width BETWEEN 1 AND 10000
        AND height BETWEEN 1 AND 10000
        AND CAST(width AS UNSIGNED) * CAST(height AS UNSIGNED) <= 25000000
    ),
    CONSTRAINT ck_media_status CHECK (status IN ('TEMP', 'BOUND', 'DELETED')),
    CONSTRAINT ck_media_expiry CHECK (
        (status = 'TEMP' AND expires_at IS NOT NULL)
        OR (status = 'BOUND' AND expires_at IS NULL)
        OR status = 'DELETED'
    )
) ENGINE=InnoDB COMMENT='阿里云 OSS 私有对象元数据；不保存签名 URL';

ALTER TABLE users
    ADD CONSTRAINT fk_users_avatar_media
    FOREIGN KEY (avatar_media_id) REFERENCES media_assets(id) ON DELETE SET NULL;

CREATE TABLE report_attachments (
    report_id       BIGINT UNSIGNED NOT NULL,
    media_id        BIGINT UNSIGNED NOT NULL,
    position        TINYINT UNSIGNED NOT NULL,
    alt_text        VARCHAR(200),
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_id, media_id),
    UNIQUE KEY uq_report_attachment_media (media_id),
    UNIQUE KEY uq_report_attachment_position (report_id, position),
    CONSTRAINT fk_report_attachment_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_report_attachment_media
        FOREIGN KEY (media_id) REFERENCES media_assets(id) ON DELETE RESTRICT,
    CONSTRAINT ck_attachment_position CHECK (position BETWEEN 1 AND 5)
) ENGINE=InnoDB COMMENT='周报图片，最多 5 张';

CREATE TABLE report_view_dedup_state (
    report_id        BIGINT UNSIGNED NOT NULL,
    user_id          BIGINT UNSIGNED NOT NULL,
    last_counted_at  DATETIME(6) NOT NULL,
    updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                     ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_id, user_id),
    KEY ix_view_dedup_user_updated (user_id, updated_at DESC),
    CONSTRAINT fk_view_dedup_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_view_dedup_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='数据库降级所需的滚动 24 小时最近计数时间';

CREATE TABLE report_view_events (
    event_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    report_id        BIGINT UNSIGNED NOT NULL,
    user_id          BIGINT UNSIGNED NOT NULL,
    trigger_type     VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    viewed_at        DATETIME(6) NOT NULL,
    created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (event_id),
    KEY ix_view_events_report_time (report_id, viewed_at DESC),
    KEY ix_view_events_user_time (user_id, viewed_at DESC),
    CONSTRAINT fk_view_event_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_view_event_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_view_trigger CHECK (
        trigger_type IN ('DWELL_3S', 'SCROLL_HALF')
    )
) ENGINE=InnoDB COMMENT='合格阅读事件事实表，用于 view_uv 校准';

CREATE TABLE report_likes (
    report_id       BIGINT UNSIGNED NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_id, user_id),
    KEY ix_report_likes_user_created (user_id, created_at DESC),
    KEY ix_report_likes_report_created (report_id, created_at DESC),
    CONSTRAINT fk_report_like_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_report_like_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='点赞事实表';

CREATE TABLE comments (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    report_id           BIGINT UNSIGNED NOT NULL,
    user_id             BIGINT UNSIGNED NOT NULL,
    parent_id           BIGINT UNSIGNED,
    content             VARCHAR(500) NOT NULL,
    normalized_hash     CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    original_hash       CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    is_anonymous        BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at          DATETIME(6),
    deleted_by          BIGINT UNSIGNED,
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_comments_id_report (id, report_id),
    KEY ix_comments_report_parent_time (report_id, parent_id, created_at, id),
    KEY ix_comments_parent_time (parent_id, created_at, id),
    KEY ix_comments_user_recent (user_id, created_at DESC),
    KEY ix_comments_duplicate_guard
        (user_id, report_id, normalized_hash, deleted_at, created_at DESC),
    KEY ix_comments_deleted_by (deleted_by),
    CONSTRAINT fk_comment_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_comment_parent_same_report
        FOREIGN KEY (parent_id, report_id)
        REFERENCES comments(id, report_id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_deleted_by
        FOREIGN KEY (deleted_by) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT ck_comments_content CHECK (
        (deleted_at IS NULL AND CHAR_LENGTH(TRIM(content)) BETWEEN 1 AND 500)
        OR (deleted_at IS NOT NULL AND content = '')
    ),
    CONSTRAINT ck_comments_delete_state CHECK (
        (deleted_at IS NULL AND deleted_by IS NULL)
        OR (deleted_at IS NOT NULL AND deleted_by IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='评论与一级回复；删除时清空正文并保留摘要哈希';

CREATE TABLE comment_mentions (
    comment_id         BIGINT UNSIGNED NOT NULL,
    mentioned_user_id BIGINT UNSIGNED NOT NULL,
    created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (comment_id, mentioned_user_id),
    KEY ix_comment_mentions_user (mentioned_user_id, created_at DESC),
    CONSTRAINT fk_comment_mention_comment
        FOREIGN KEY (comment_id) REFERENCES comments(id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_mention_user
        FOREIGN KEY (mentioned_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='显式提及成员';

CREATE TABLE favorites (
    report_id       BIGINT UNSIGNED NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (report_id, user_id),
    KEY ix_favorites_user_created (user_id, created_at DESC, report_id),
    CONSTRAINT fk_favorite_report
        FOREIGN KEY (report_id) REFERENCES reports(id) ON DELETE CASCADE,
    CONSTRAINT fk_favorite_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='收藏计数事实；分组关系不影响 favorite_count';

CREATE TABLE favorite_groups (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id         BIGINT UNSIGNED NOT NULL,
    name            VARCHAR(30) NOT NULL,
    normalized_name VARCHAR(30) GENERATED ALWAYS AS (LOWER(TRIM(name))) STORED,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                    ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_favorite_groups_id_user (id, user_id),
    UNIQUE KEY uq_favorite_groups_user_name (user_id, normalized_name),
    CONSTRAINT fk_favorite_group_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_favorite_group_name CHECK (
        CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 30
    )
) ENGINE=InnoDB COMMENT='用户自定义收藏分组';

CREATE TABLE favorite_group_items (
    group_id        BIGINT UNSIGNED NOT NULL,
    report_id       BIGINT UNSIGNED NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (group_id, report_id),
    KEY ix_favorite_group_items_report_user (report_id, user_id),
    CONSTRAINT fk_group_item_owned_group
        FOREIGN KEY (group_id, user_id)
        REFERENCES favorite_groups(id, user_id) ON DELETE CASCADE,
    CONSTRAINT fk_group_item_existing_favorite
        FOREIGN KEY (report_id, user_id)
        REFERENCES favorites(report_id, user_id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='一篇收藏可进入多个分组';

CREATE TABLE notifications (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id             BIGINT UNSIGNED NOT NULL,
    type                VARCHAR(30) NOT NULL,
    title               VARCHAR(120) NOT NULL,
    payload             JSON NOT NULL DEFAULT (JSON_OBJECT()),
    aggregation_key     VARCHAR(160),
    actor_count         INT UNSIGNED NOT NULL DEFAULT 1,
    is_read             BOOLEAN NOT NULL DEFAULT FALSE,
    read_at             DATETIME(6),
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_notifications_aggregation
        (user_id, type, aggregation_key),
    KEY ix_notifications_user_created (user_id, created_at DESC, id DESC),
    KEY ix_notifications_user_unread (user_id, is_read, created_at DESC),
    CONSTRAINT fk_notification_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_notification_type CHECK (
        type IN (
            'REPORT_LIKED', 'COMMENT_CREATED', 'MENTIONED',
            'REPORT_REMINDER', 'REPORT_FEATURED'
        )
    ),
    CONSTRAINT ck_notification_payload CHECK (JSON_TYPE(payload) = 'OBJECT'),
    CONSTRAINT ck_notification_actor_count CHECK (actor_count >= 1),
    CONSTRAINT ck_notification_read CHECK (
        (is_read = FALSE AND read_at IS NULL)
        OR (is_read = TRUE AND read_at IS NOT NULL)
    )
) ENGINE=InnoDB COMMENT='站内通知；aggregation_key 为 NULL 时不聚合';

CREATE TABLE system_settings (
    setting_key     VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    setting_value   JSON NOT NULL,
    description     VARCHAR(300) NOT NULL,
    updated_by      BIGINT UNSIGNED,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                    ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (setting_key),
    KEY ix_system_settings_updated_by (updated_by),
    CONSTRAINT fk_system_setting_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB COMMENT='可审计系统配置';

INSERT INTO system_settings (setting_key, setting_value, description) VALUES
    ('anonymous_comments_enabled', CAST('false' AS JSON), '是否允许前台匿名评论，默认关闭'),
    ('report_reminder_enabled', CAST('true' AS JSON), '是否启用周报提醒'),
    ('report_reminder_time', CAST('"SUN 20:00"' AS JSON), '提醒时间，按 Asia/Shanghai 解释') AS new
ON DUPLICATE KEY UPDATE
    description = new.description;

CREATE TABLE outbox_events (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    event_key           VARCHAR(160) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    aggregate_type      VARCHAR(40) NOT NULL,
    aggregate_id        VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    event_type          VARCHAR(80) NOT NULL,
    payload             JSON NOT NULL,
    status              VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    attempt_count       INT UNSIGNED NOT NULL DEFAULT 0,
    next_attempt_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at        DATETIME(6),
    last_error          VARCHAR(500),
    created_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uq_outbox_event_key (event_key),
    KEY ix_outbox_pending (status, next_attempt_at, id),
    CONSTRAINT ck_outbox_payload CHECK (JSON_TYPE(payload) = 'OBJECT'),
    CONSTRAINT ck_outbox_status CHECK (
        status IN ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED')
    ),
    CONSTRAINT ck_outbox_published CHECK (
        (status = 'PUBLISHED' AND published_at IS NOT NULL)
        OR status <> 'PUBLISHED'
    )
) ENGINE=InnoDB COMMENT='事务 Outbox';

CREATE TABLE idempotency_records (
    idempotency_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id         BIGINT UNSIGNED NOT NULL,
    operation       VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash    CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    response_status SMALLINT UNSIGNED NOT NULL,
    response_body   JSON NOT NULL,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expires_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id, operation, idempotency_key),
    KEY ix_idempotency_expiry (expires_at),
    CONSTRAINT fk_idempotency_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_idempotency_status CHECK (response_status BETWEEN 200 AND 599),
    CONSTRAINT ck_idempotency_expiry CHECK (expires_at > created_at)
) ENGINE=InnoDB COMMENT='非天然幂等接口结果缓存';

CREATE TABLE audit_logs (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    actor_id        BIGINT UNSIGNED,
    action          VARCHAR(80) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_type     VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_id       VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_id      VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    ip_address      VARBINARY(16) COMMENT 'INET6_ATON 结果',
    before_data     JSON,
    after_data      JSON,
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY ix_audit_target (target_type, target_id, created_at DESC),
    KEY ix_audit_actor (actor_id, created_at DESC),
    KEY ix_audit_created (created_at DESC),
    CONSTRAINT fk_audit_actor
        FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT ck_audit_before CHECK (
        before_data IS NULL OR JSON_TYPE(before_data) = 'OBJECT'
    ),
    CONSTRAINT ck_audit_after CHECK (
        after_data IS NULL OR JSON_TYPE(after_data) = 'OBJECT'
    )
) ENGINE=InnoDB COMMENT='在线保留至少 180 天，不记录凭证或完整敏感正文';

CREATE TABLE scheduler_locks (
    name        VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    lock_until DATETIME(3) NOT NULL,
    locked_at  DATETIME(3) NOT NULL,
    locked_by  VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
) ENGINE=InnoDB COMMENT='ShedLock 多实例定时任务锁';

DELIMITER //

CREATE TRIGGER trg_users_membership_insert
AFTER INSERT ON users
FOR EACH ROW
BEGIN
    INSERT INTO user_membership_history
        (user_id, department_id, role, status, valid_from)
    VALUES
        (NEW.id, NEW.department_id, NEW.role, NEW.status, UTC_TIMESTAMP(6));
END//

CREATE TRIGGER trg_users_membership_update
AFTER UPDATE ON users
FOR EACH ROW
BEGIN
    IF NOT (
        NEW.department_id <=> OLD.department_id
        AND NEW.role <=> OLD.role
        AND NEW.status <=> OLD.status
    ) THEN
        UPDATE user_membership_history
           SET valid_to = UTC_TIMESTAMP(6)
         WHERE user_id = NEW.id
           AND valid_to IS NULL;

        INSERT INTO user_membership_history
            (user_id, department_id, role, status, valid_from)
        VALUES
            (NEW.id, NEW.department_id, NEW.role, NEW.status, UTC_TIMESTAMP(6));
    END IF;
END//

CREATE TRIGGER trg_report_tags_limit
BEFORE INSERT ON report_tags
FOR EACH ROW
BEGIN
    DECLARE v_report_id BIGINT UNSIGNED;
    DECLARE v_count INT;

    SELECT id INTO v_report_id
      FROM reports
     WHERE id = NEW.report_id
     FOR UPDATE;

    SELECT COUNT(*) INTO v_count
      FROM report_tags
     WHERE report_id = NEW.report_id;

    IF v_count >= 8 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'a report can contain at most 8 tags';
    END IF;
END//

CREATE TRIGGER trg_report_attachment_validate
BEFORE INSERT ON report_attachments
FOR EACH ROW
BEGIN
    DECLARE v_author_id BIGINT UNSIGNED;
    DECLARE v_owner_id BIGINT UNSIGNED;
    DECLARE v_status VARCHAR(10);
    DECLARE v_count INT;

    SELECT r.author_id, m.owner_id, m.status
      INTO v_author_id, v_owner_id, v_status
      FROM reports r
      JOIN media_assets m ON m.id = NEW.media_id
     WHERE r.id = NEW.report_id
     FOR UPDATE;

    SELECT COUNT(*) INTO v_count
      FROM report_attachments
     WHERE report_id = NEW.report_id;

    IF v_count >= 5 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'a report can contain at most 5 images';
    END IF;

    IF v_author_id <> v_owner_id OR v_status = 'DELETED' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'media asset cannot be bound to this report';
    END IF;
END//

CREATE TRIGGER trg_report_attachment_bind
AFTER INSERT ON report_attachments
FOR EACH ROW
BEGIN
    UPDATE media_assets
       SET status = 'BOUND',
           expires_at = NULL
     WHERE id = NEW.media_id;
END//

CREATE TRIGGER trg_report_attachment_release
AFTER DELETE ON report_attachments
FOR EACH ROW
BEGIN
    UPDATE media_assets
       SET status = 'TEMP',
           expires_at = DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 24 HOUR)
     WHERE id = OLD.media_id
       AND status <> 'DELETED';
END//

CREATE TRIGGER trg_report_likes_validate
BEFORE INSERT ON report_likes
FOR EACH ROW
BEGIN
    DECLARE v_status VARCHAR(12);
    DECLARE v_visibility VARCHAR(12);

    SELECT status, visibility
      INTO v_status, v_visibility
      FROM reports
     WHERE id = NEW.report_id
     FOR UPDATE;

    IF v_status <> 'PUBLISHED' OR v_visibility = 'PRIVATE' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'report does not accept interactions';
    END IF;
END//

CREATE TRIGGER trg_report_likes_count_insert
AFTER INSERT ON report_likes
FOR EACH ROW
BEGIN
    UPDATE reports
       SET like_count = like_count + 1
     WHERE id = NEW.report_id;
END//

CREATE TRIGGER trg_report_likes_count_delete
AFTER DELETE ON report_likes
FOR EACH ROW
BEGIN
    UPDATE reports
       SET like_count = IF(like_count > 0, like_count - 1, 0)
     WHERE id = OLD.report_id;
END//

CREATE TRIGGER trg_comments_validate_insert
BEFORE INSERT ON comments
FOR EACH ROW
BEGIN
    DECLARE v_status VARCHAR(12);
    DECLARE v_visibility VARCHAR(12);
    DECLARE v_parent_count INT DEFAULT 0;
    DECLARE v_grand_parent_id BIGINT UNSIGNED;

    SELECT status, visibility
      INTO v_status, v_visibility
      FROM reports
     WHERE id = NEW.report_id
     FOR UPDATE;

    IF v_status <> 'PUBLISHED' OR v_visibility = 'PRIVATE' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'report does not accept interactions';
    END IF;

    IF NEW.parent_id IS NOT NULL THEN
        SELECT COUNT(*), MAX(parent_id)
          INTO v_parent_count, v_grand_parent_id
          FROM comments
         WHERE id = NEW.parent_id
           AND report_id = NEW.report_id;

        IF v_parent_count = 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'parent comment does not belong to report';
        END IF;

        IF v_grand_parent_id IS NOT NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'comments support at most one reply level';
        END IF;
    END IF;
END//

CREATE TRIGGER trg_comments_validate_update
BEFORE UPDATE ON comments
FOR EACH ROW
BEGIN
    IF NOT (
        NEW.report_id <=> OLD.report_id
        AND NEW.user_id <=> OLD.user_id
        AND NEW.parent_id <=> OLD.parent_id
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'comment ownership and hierarchy are immutable';
    END IF;
END//

CREATE TRIGGER trg_comments_count_insert
AFTER INSERT ON comments
FOR EACH ROW
BEGIN
    IF NEW.deleted_at IS NULL THEN
        UPDATE reports
           SET comment_count = comment_count + 1
         WHERE id = NEW.report_id;
    END IF;
END//

CREATE TRIGGER trg_comments_count_update
AFTER UPDATE ON comments
FOR EACH ROW
BEGIN
    IF OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL THEN
        UPDATE reports
           SET comment_count = IF(comment_count > 0, comment_count - 1, 0)
         WHERE id = NEW.report_id;
    ELSEIF OLD.deleted_at IS NOT NULL AND NEW.deleted_at IS NULL THEN
        UPDATE reports
           SET comment_count = comment_count + 1
         WHERE id = NEW.report_id;
    END IF;
END//

CREATE TRIGGER trg_comments_count_delete
AFTER DELETE ON comments
FOR EACH ROW
BEGIN
    IF OLD.deleted_at IS NULL THEN
        UPDATE reports
           SET comment_count = IF(comment_count > 0, comment_count - 1, 0)
         WHERE id = OLD.report_id;
    END IF;
END//

CREATE TRIGGER trg_favorites_validate
BEFORE INSERT ON favorites
FOR EACH ROW
BEGIN
    DECLARE v_status VARCHAR(12);
    DECLARE v_visibility VARCHAR(12);

    SELECT status, visibility
      INTO v_status, v_visibility
      FROM reports
     WHERE id = NEW.report_id
     FOR UPDATE;

    IF v_status <> 'PUBLISHED' OR v_visibility = 'PRIVATE' THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'report does not accept interactions';
    END IF;
END//

CREATE TRIGGER trg_favorites_count_insert
AFTER INSERT ON favorites
FOR EACH ROW
BEGIN
    UPDATE reports
       SET favorite_count = favorite_count + 1
     WHERE id = NEW.report_id;
END//

CREATE TRIGGER trg_favorites_count_delete
AFTER DELETE ON favorites
FOR EACH ROW
BEGIN
    UPDATE reports
       SET favorite_count = IF(favorite_count > 0, favorite_count - 1, 0)
     WHERE id = OLD.report_id;
END//

-- Redis Stream 消费者调用；过程自行管理单事件事务，event_id 保证幂等。
CREATE PROCEDURE sp_apply_report_view_event(
    IN p_event_id CHAR(36),
    IN p_report_id BIGINT UNSIGNED,
    IN p_user_id BIGINT UNSIGNED,
    IN p_trigger_type VARCHAR(20),
    IN p_viewed_at DATETIME(6),
    OUT p_counted BOOLEAN
)
MODIFIES SQL DATA
main: BEGIN
    DECLARE v_exists BOOLEAN DEFAULT TRUE;
    DECLARE v_author_id BIGINT UNSIGNED;
    DECLARE v_inserted INT DEFAULT 0;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SET p_counted = FALSE;
    START TRANSACTION;

    BEGIN
        DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_exists = FALSE;
        SELECT author_id
          INTO v_author_id
          FROM reports
         WHERE id = p_report_id
           AND status = 'PUBLISHED'
           AND visibility <> 'PRIVATE'
         FOR UPDATE;
    END;

    IF v_exists = FALSE OR v_author_id = p_user_id THEN
        COMMIT;
        LEAVE main;
    END IF;

    INSERT IGNORE INTO report_view_events
        (event_id, report_id, user_id, trigger_type, viewed_at)
    VALUES
        (p_event_id, p_report_id, p_user_id, p_trigger_type, p_viewed_at);
    SET v_inserted = ROW_COUNT();

    IF v_inserted = 0 THEN
        COMMIT;
        LEAVE main;
    END IF;

    INSERT INTO report_view_dedup_state
        (report_id, user_id, last_counted_at)
    VALUES
        (p_report_id, p_user_id, p_viewed_at)
    ON DUPLICATE KEY UPDATE
        last_counted_at = GREATEST(last_counted_at, p_viewed_at),
        updated_at = UTC_TIMESTAMP(6);

    UPDATE reports
       SET view_uv = view_uv + 1
     WHERE id = p_report_id;

    SET p_counted = TRUE;
    COMMIT;
END//

-- Redis 故障降级调用；调用前仍须在 API 层完成资源可见性鉴权。
CREATE PROCEDURE sp_record_report_view_fallback(
    IN p_event_id CHAR(36),
    IN p_report_id BIGINT UNSIGNED,
    IN p_user_id BIGINT UNSIGNED,
    IN p_trigger_type VARCHAR(20),
    IN p_viewed_at DATETIME(6),
    OUT p_counted BOOLEAN
)
MODIFIES SQL DATA
main: BEGIN
    DECLARE v_exists BOOLEAN DEFAULT TRUE;
    DECLARE v_author_id BIGINT UNSIGNED;
    DECLARE v_last_counted_at DATETIME(6);
    DECLARE v_qualified BOOLEAN DEFAULT FALSE;
    DECLARE v_inserted INT DEFAULT 0;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SET p_counted = FALSE;
    START TRANSACTION;

    BEGIN
        DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_exists = FALSE;
        SELECT author_id
          INTO v_author_id
          FROM reports
         WHERE id = p_report_id
           AND status = 'PUBLISHED'
           AND visibility <> 'PRIVATE'
         FOR UPDATE;
    END;

    IF v_exists = FALSE OR v_author_id = p_user_id THEN
        COMMIT;
        LEAVE main;
    END IF;

    INSERT IGNORE INTO report_view_dedup_state
        (report_id, user_id, last_counted_at)
    VALUES
        (p_report_id, p_user_id, p_viewed_at);

    IF ROW_COUNT() = 1 THEN
        SET v_qualified = TRUE;
    ELSE
        SELECT last_counted_at
          INTO v_last_counted_at
          FROM report_view_dedup_state
         WHERE report_id = p_report_id
           AND user_id = p_user_id
         FOR UPDATE;

        IF v_last_counted_at <= DATE_SUB(p_viewed_at, INTERVAL 24 HOUR) THEN
            UPDATE report_view_dedup_state
               SET last_counted_at = p_viewed_at,
                   updated_at = UTC_TIMESTAMP(6)
             WHERE report_id = p_report_id
               AND user_id = p_user_id;
            SET v_qualified = TRUE;
        END IF;
    END IF;

    IF v_qualified = FALSE THEN
        COMMIT;
        LEAVE main;
    END IF;

    INSERT IGNORE INTO report_view_events
        (event_id, report_id, user_id, trigger_type, viewed_at)
    VALUES
        (p_event_id, p_report_id, p_user_id, p_trigger_type, p_viewed_at);
    SET v_inserted = ROW_COUNT();

    IF v_inserted = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'duplicate view event id';
    END IF;

    UPDATE reports
       SET view_uv = view_uv + 1
     WHERE id = p_report_id;

    SET p_counted = TRUE;
    COMMIT;
END//

DELIMITER ;
