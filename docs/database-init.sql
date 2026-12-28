-- ============================================================
-- Six Degrees 完整设计参考。开发环境通过 Flyway 建表，请勿在运行库导入此文件。
-- 适用数据库：MySQL 8.x（本地验证版本 8.4.13）
-- 说明：
--   1. 本脚本包含用户、文件、交易、评论、标签五个模块的 11 张表。
--   2. 运行脚本包含登录、资料、好友关系和三张文件表。
--   3. 所有表统一包含 create_time、update_time 时间字段。
--   4. 表结构、字段类型和索引用法在 docs/er-diagram.md 中说明。
-- ============================================================

-- ------------------------------------------------------------
-- 一、用户系统
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS tb_user_login (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    user_id VARCHAR(32) NOT NULL COMMENT '用户ID',
    password VARCHAR(64) NOT NULL COMMENT '用户密码，保存加密后的值',
    deleted TINYINT NOT NULL DEFAULT 1 COMMENT '是否删除：0-删除，1-未删除',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_login_user_id (user_id),
    KEY idx_tb_user_login_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户登录表';

CREATE TABLE IF NOT EXISTS tb_user_info (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户主键ID，关联 tb_user_login.id',
    user_name VARCHAR(32) NOT NULL COMMENT '用户名',
    user_gender TINYINT NOT NULL DEFAULT 0 COMMENT '用户性别：0-男性，1-女性',
    user_signature VARCHAR(128) NULL COMMENT '用户签名',
    user_profile VARCHAR(512) NULL COMMENT '用户头像链接',
    money DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '用户资产',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_info_user_id (user_id),
    CONSTRAINT fk_tb_user_info_user_login
        FOREIGN KEY (user_id) REFERENCES tb_user_login (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户信息表';

CREATE TABLE IF NOT EXISTS tb_user_friend (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户主键ID，关联 tb_user_login.id',
    friend_id BIGINT NOT NULL COMMENT '好友主键ID，关联 tb_user_login.id',
    friend_closeness INT NOT NULL DEFAULT 0 COMMENT '亲密度',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_friend_user_friend (user_id, friend_id),
    KEY idx_tb_user_friend_friend_id (friend_id),
    CONSTRAINT fk_tb_user_friend_user_login
        FOREIGN KEY (user_id) REFERENCES tb_user_login (id),
    CONSTRAINT fk_tb_user_friend_friend_login
        FOREIGN KEY (friend_id) REFERENCES tb_user_login (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户好友表';

-- ------------------------------------------------------------
-- 二、文件系统
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS tb_file_basic (
    file_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    file_url VARCHAR(512) NOT NULL COMMENT '文件实际保存的地址',
    file_status TINYINT NOT NULL DEFAULT 0 COMMENT '文件状态：0-上传中，1-上传完成，2-上传失败',
    file_size BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    file_hash VARCHAR(64) NOT NULL COMMENT '文件哈希，防止重复上传',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (file_id),
    UNIQUE KEY uk_tb_file_basic_file_hash (file_hash),
    KEY idx_tb_file_basic_status_time (file_status, update_time),
    KEY idx_tb_file_basic_newest (create_time, file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件基础信息表';

CREATE TABLE IF NOT EXISTS tb_file_info (
    info_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    file_id BIGINT NOT NULL COMMENT '文件ID，关联 tb_file_basic.file_id',
    file_name VARCHAR(255) NOT NULL COMMENT '文件名字',
    description VARCHAR(512) NULL COMMENT '文件描述',
    file_view BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '浏览量',
    file_download BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '下载量',
    owner_id BIGINT NOT NULL COMMENT '文件所属人，关联 tb_user_login.id',
    permission TINYINT NOT NULL DEFAULT 0 COMMENT '文件权限：0-所有人可见，1-仅好友可见，2-仅自己可见',
    file_price DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '文件价格',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (info_id),
    UNIQUE KEY uk_tb_file_info_file_id (file_id),
    KEY idx_tb_file_info_file_view (file_view),
    KEY idx_tb_file_info_file_download (file_download),
    KEY idx_tb_file_info_owner_id (owner_id),
    KEY idx_tb_file_info_permission (permission),
    CONSTRAINT fk_tb_file_info_file_basic
        FOREIGN KEY (file_id) REFERENCES tb_file_basic (file_id),
    CONSTRAINT fk_tb_file_info_owner_login
        FOREIGN KEY (owner_id) REFERENCES tb_user_login (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件信息表';

-- 文件删除快照表：删除文件前先写入 file_id 与 file_url，再删除 tb_file_info、tb_file_basic 记录。
-- 不建指向 tb_file_basic 的外键（原文件记录随后会被删除）；file_id 唯一，防止同一文件重复写入快照。
CREATE TABLE IF NOT EXISTS tb_file_delete (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '删除记录ID',
    file_id BIGINT NOT NULL COMMENT '被删除文件ID（原 tb_file_basic.file_id）',
    file_url VARCHAR(512) NOT NULL COMMENT '被删除文件的物理存储引用（删除瞬间的快照）',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_file_delete_file_id (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件删除快照表';

-- ------------------------------------------------------------
-- 三、交易系统
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS tb_transaction_info (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    transaction_id BIGINT UNSIGNED NOT NULL COMMENT '流水单号',
    file_id BIGINT NOT NULL COMMENT '文件ID，关联 tb_file_basic.file_id',
    file_price DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '交易价格',
    user_profit DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '用户收益',
    profit_percent DECIMAL(5, 2) NOT NULL DEFAULT 0.00 COMMENT '收益比例',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_transaction_info_transaction_id (transaction_id),
    KEY idx_tb_transaction_info_file_id (file_id),
    CONSTRAINT fk_tb_transaction_info_file_basic
        FOREIGN KEY (file_id) REFERENCES tb_file_basic (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='交易账单';

-- ------------------------------------------------------------
-- 四、评论系统
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS tb_comment_info (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    file_id BIGINT NOT NULL COMMENT '文件ID，关联 tb_file_basic.file_id',
    commenter_user_id BIGINT NOT NULL COMMENT '评论人ID，关联 tb_user_login.id',
    comment TEXT NOT NULL COMMENT '评论内容',
    deleted TINYINT NOT NULL DEFAULT 1 COMMENT '是否删除：0-删除，1-未删除',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_tb_comment_info_file_id (file_id),
    KEY idx_tb_comment_info_commenter_user_id (commenter_user_id),
    KEY idx_tb_comment_info_deleted (deleted),
    CONSTRAINT fk_tb_comment_info_file_basic
        FOREIGN KEY (file_id) REFERENCES tb_file_basic (file_id),
    CONSTRAINT fk_tb_comment_info_commenter_login
        FOREIGN KEY (commenter_user_id) REFERENCES tb_user_login (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件评论表';

CREATE TABLE IF NOT EXISTS tb_reply_info (
    reply_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    comment_id BIGINT NOT NULL COMMENT '评论ID，关联 tb_comment_info.id',
    reply_user_id BIGINT NOT NULL COMMENT '回帖用户ID，关联 tb_user_login.id',
    replied_id BIGINT NULL COMMENT '被回复的回复ID，回复顶层评论时为空',
    reply_comment TEXT NOT NULL COMMENT '回复内容',
    deleted TINYINT NOT NULL DEFAULT 1 COMMENT '是否删除：0-删除，1-未删除',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (reply_id),
    KEY idx_tb_reply_info_comment_id (comment_id),
    KEY idx_tb_reply_info_reply_user_id (reply_user_id),
    KEY idx_tb_reply_info_replied_id (replied_id),
    KEY idx_tb_reply_info_deleted (deleted),
    CONSTRAINT fk_tb_reply_info_comment
        FOREIGN KEY (comment_id) REFERENCES tb_comment_info (id),
    CONSTRAINT fk_tb_reply_info_reply_user_login
        FOREIGN KEY (reply_user_id) REFERENCES tb_user_login (id),
    CONSTRAINT fk_tb_reply_info_replied
        FOREIGN KEY (replied_id) REFERENCES tb_reply_info (reply_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='评论的回复表';

CREATE TABLE IF NOT EXISTS tb_tag_info (
    tag_id VARCHAR(8) NOT NULL COMMENT '标签ID',
    tag_name VARCHAR(32) NOT NULL COMMENT '标签名字',
    tag_view BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '标签浏览量',
    deleted TINYINT NOT NULL DEFAULT 1 COMMENT '是否删除：0-删除，1-未删除',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (tag_id),
    UNIQUE KEY uk_tb_tag_info_tag_name (tag_name),
    KEY idx_tb_tag_info_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='标签表';

CREATE TABLE IF NOT EXISTS tb_file_tag (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    file_id BIGINT NOT NULL COMMENT '文件ID，关联 tb_file_basic.file_id',
    tag_id VARCHAR(8) NOT NULL COMMENT '标签ID，关联 tb_tag_info.tag_id',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_file_tag_file_tag (file_id, tag_id),
    KEY idx_tb_file_tag_tag_id (tag_id),
    CONSTRAINT fk_tb_file_tag_file_basic
        FOREIGN KEY (file_id) REFERENCES tb_file_basic (file_id),
    CONSTRAINT fk_tb_file_tag_tag_info
        FOREIGN KEY (tag_id) REFERENCES tb_tag_info (tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='文件标签表';
