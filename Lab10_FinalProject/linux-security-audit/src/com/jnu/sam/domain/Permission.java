package com.jnu.sam.domain;

/**
 * 系统权限点。
 *
 * <p>采用 RBAC 模型：权限授予角色，角色再授予用户。新增功能时只需增加权限点，
 * 无需修改用户表结构。</p>
 */
public enum Permission {

    MONITOR_VIEW("查看监控数据"),
    SERVER_MANAGE("服务器节点管理"),
    ALERT_VIEW("查看告警"),
    ALERT_HANDLE("处理告警"),
    ALERT_BLOCK("阻断攻击源 IP"),
    LOG_AUDIT("日志基线维护与完整性校验"),
    REPORT_EXPORT("生成与导出审计报表"),
    RULE_MANAGE("告警规则管理"),
    USER_MANAGE("用户管理");

    private final String label;

    Permission(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
