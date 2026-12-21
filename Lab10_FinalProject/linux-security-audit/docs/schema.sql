-- ============================================================
-- Linux 服务器安全监控与审计平台 —— 数据库结构（MySQL 8.0）
-- 对应实验五 E-R 设计：SYS_SERVER / LOG_AUDIT / SYS_ALERT
-- 字符集 utf8mb4，所有表满足第三范式
-- ============================================================

CREATE DATABASE IF NOT EXISTS security_audit
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE security_audit;

-- 系统用户（RBAC 的角色以枚举存储）
CREATE TABLE IF NOT EXISTS SYS_USER (
    user_id        VARCHAR(32)  NOT NULL COMMENT '用户主键',
    username       VARCHAR(32)  NOT NULL COMMENT '登录名',
    display_name   VARCHAR(64)  NOT NULL COMMENT '显示名称',
    role_code      VARCHAR(16)  NOT NULL COMMENT '角色：ADMIN/AUDITOR',
    password_hash  VARCHAR(255) NOT NULL COMMENT 'PBKDF2 散列值',
    salt           VARCHAR(64)  NOT NULL COMMENT '口令盐值',
    enabled        TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否启用',
    last_login_at  DATETIME     NULL COMMENT '最近登录时间',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB COMMENT = '系统用户表';

-- 被监控服务器节点
CREATE TABLE IF NOT EXISTS SYS_SERVER (
    server_id       VARCHAR(32)  NOT NULL COMMENT '节点主键',
    hostname        VARCHAR(64)  NOT NULL COMMENT '主机名',
    ip              VARCHAR(15)  NOT NULL COMMENT 'IPv4 地址',
    os_version      VARCHAR(64)  NOT NULL COMMENT '操作系统版本',
    agent_version   VARCHAR(32)  NOT NULL DEFAULT 'unknown' COMMENT 'Agent 版本',
    status          VARCHAR(16)  NOT NULL DEFAULT 'UNKNOWN' COMMENT 'ONLINE/OFFLINE/UNKNOWN',
    last_heartbeat  DATETIME     NULL COMMENT '最近心跳时间',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (server_id),
    UNIQUE KEY uk_server_ip (ip),
    KEY idx_server_status (status)
) ENGINE = InnoDB COMMENT = '服务器节点表';

-- 日志文件哈希快照（含链式哈希，防篡改审计的核心表）
CREATE TABLE IF NOT EXISTS LOG_AUDIT (
    snapshot_id    VARCHAR(32)  NOT NULL COMMENT '快照主键',
    server_id      VARCHAR(32)  NOT NULL COMMENT '所属节点，外键',
    file_path      VARCHAR(255) NOT NULL COMMENT '日志文件绝对路径',
    file_size      BIGINT       NOT NULL DEFAULT 0 COMMENT '文件字节数',
    content_hash   CHAR(64)     NOT NULL COMMENT 'SHA-256 内容摘要',
    prev_hash      CHAR(64)     NOT NULL COMMENT '前序链哈希，基线为 GENESIS',
    chain_hash     CHAR(64)     NOT NULL COMMENT '本条链哈希',
    is_baseline    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否基线',
    operator_id    VARCHAR(32)  NULL COMMENT '操作人',
    captured_at    DATETIME(3)  NOT NULL COMMENT '采集时间（毫秒精度）',
    PRIMARY KEY (snapshot_id),
    KEY idx_log_server_file_time (server_id, file_path, captured_at),
    CONSTRAINT fk_log_server FOREIGN KEY (server_id)
        REFERENCES SYS_SERVER (server_id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '日志哈希快照表';

-- 告警（TamperAlert 通过 alert_type 与扩展字段区分）
CREATE TABLE IF NOT EXISTS SYS_ALERT (
    alert_id       VARCHAR(32)  NOT NULL COMMENT '告警主键',
    alert_type     VARCHAR(16)  NOT NULL COMMENT 'LOG_TAMPER/CPU/MEM/DISK/AGENT',
    severity       VARCHAR(16)  NOT NULL COMMENT 'LOW/MEDIUM/HIGH/CRITICAL',
    server_id      VARCHAR(32)  NULL COMMENT '关联节点',
    source_ip      VARCHAR(15)  NULL COMMENT '来源 IP',
    title          VARCHAR(128) NOT NULL COMMENT '告警标题',
    detail         TEXT         NULL COMMENT '详情',
    file_path      VARCHAR(255) NULL COMMENT '篡改告警的文件路径',
    expected_hash  CHAR(64)     NULL COMMENT '期望摘要',
    actual_hash    CHAR(64)     NULL COMMENT '实际摘要',
    status         VARCHAR(16)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/ACKNOWLEDGED/RESOLVED/IGNORED',
    acknowledged_by VARCHAR(64) NULL,
    acknowledged_at DATETIME    NULL,
    resolved_by    VARCHAR(64)  NULL,
    resolved_at    DATETIME     NULL,
    resolution     VARCHAR(255) NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (alert_id),
    KEY idx_alert_status_time (status, created_at),
    KEY idx_alert_server (server_id),
    CONSTRAINT fk_alert_server FOREIGN KEY (server_id)
        REFERENCES SYS_SERVER (server_id) ON DELETE SET NULL
) ENGINE = InnoDB COMMENT = '安全告警表';

-- IP 阻断记录
CREATE TABLE IF NOT EXISTS BLOCK_RECORD (
    block_id       VARCHAR(32)  NOT NULL,
    ip             VARCHAR(15)  NOT NULL,
    reason         VARCHAR(255) NOT NULL,
    alert_id       VARCHAR(32)  NULL COMMENT '关联告警',
    firewall_rule  VARCHAR(64)  NOT NULL COMMENT '防火墙规则 ID',
    operator_id    VARCHAR(32)  NOT NULL,
    operator_name  VARCHAR(64)  NOT NULL,
    expire_at      DATETIME     NULL COMMENT '到期时间，空表示永久',
    active         TINYINT(1)   NOT NULL DEFAULT 1,
    released_at    DATETIME     NULL,
    released_by    VARCHAR(64)  NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (block_id),
    KEY idx_block_ip_active (ip, active)
) ENGINE = InnoDB COMMENT = '攻击源阻断记录表';

-- 审计操作日志
CREATE TABLE IF NOT EXISTS OPERATION_LOG (
    log_id         VARCHAR(32)  NOT NULL,
    actor_id       VARCHAR(32)  NOT NULL,
    actor_name     VARCHAR(64)  NOT NULL,
    action         VARCHAR(64)  NOT NULL COMMENT 'LOGIN/BLOCK_IP/INIT_LOG_BASELINE 等',
    target_type    VARCHAR(32)  NULL,
    target_id      VARCHAR(32)  NULL,
    detail         VARCHAR(512) NULL,
    result         VARCHAR(16)  NOT NULL DEFAULT 'SUCCESS',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (log_id),
    KEY idx_oplog_time (created_at),
    KEY idx_oplog_actor (actor_id)
) ENGINE = InnoDB COMMENT = '审计操作日志表';
