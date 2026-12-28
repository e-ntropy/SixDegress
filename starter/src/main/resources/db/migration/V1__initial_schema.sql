CREATE TABLE IF NOT EXISTS tb_user_login (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id VARCHAR(32) NOT NULL,
    password VARCHAR(64) NOT NULL,
    deleted TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_login_user_id (user_id),
    KEY idx_tb_user_login_deleted (deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS tb_user_info (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    user_name VARCHAR(32) NOT NULL,
    user_gender TINYINT NOT NULL DEFAULT 0,
    user_signature VARCHAR(128) NULL,
    user_profile VARCHAR(512) NULL,
    money DECIMAL(18, 2) NOT NULL DEFAULT 0.00,
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_tb_user_info_user_id (user_id),
    CONSTRAINT fk_tb_user_info_user_login
        FOREIGN KEY (user_id) REFERENCES tb_user_login (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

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
