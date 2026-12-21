package com.jnu.sam.domain;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * 系统角色。
 *
 * <p>系统管理员负责节点、规则与用户管理；安全审计员聚焦告警查看、日志校验、
 * 攻击源阻断与报表导出，二者权限遵循最小授权原则。</p>
 */
public enum Role {

    ADMIN("系统管理员", EnumSet.allOf(Permission.class)),

    AUDITOR("安全审计员", EnumSet.of(
            Permission.MONITOR_VIEW,
            Permission.ALERT_VIEW,
            Permission.ALERT_HANDLE,
            Permission.ALERT_BLOCK,
            Permission.LOG_AUDIT,
            Permission.REPORT_EXPORT));

    private final String label;
    private final Set<Permission> permissions;

    Role(String label, Set<Permission> permissions) {
        this.label = label;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public String getLabel() { return label; }
    public Set<Permission> getPermissions() { return permissions; }

    public boolean has(Permission permission) {
        return permission != null && permissions.contains(permission);
    }

    public static Role of(String name) {
        if (name == null) {
            return null;
        }
        for (Role role : values()) {
            if (role.name().equalsIgnoreCase(name.trim())) {
                return role;
            }
        }
        return null;
    }
}
