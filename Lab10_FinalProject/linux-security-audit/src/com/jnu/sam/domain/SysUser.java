package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.common.Ids;
import com.jnu.sam.util.Passwords;

import java.time.Instant;

/**
 * 系统用户。
 *
 * <p>口令不以明文保存：创建时生成随机盐值，使用 PBKDF2 散列后仅持久化
 * 散列值与盐值。用户权限由角色间接决定，符合 RBAC 设计。</p>
 */
public class SysUser {

    private final String id;
    private final String username;
    private final String displayName;
    private final Role role;
    private final Instant createdAt;
    private String passwordHash;
    private String salt;
    private boolean enabled;
    private Instant lastLoginAt;

    private SysUser(String id, String username, String displayName, Role role,
                    String passwordHash, String salt, Instant createdAt) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.role = role;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.createdAt = createdAt;
        this.enabled = true;
    }

    public static SysUser create(String username, String displayName, Role role, String rawPassword) {
        String name = Checks.requireText(username, "用户名");
        Checks.require(name.matches("[A-Za-z0-9_]{3,32}"),
                "用户名只能由字母、数字与下划线组成，长度为 3-32 个字符");
        String shown = Checks.requireText(displayName, "显示名称");
        Role assignedRole = Checks.requireNotNull(role, "角色");
        String raw = Checks.requireText(rawPassword, "初始密码");
        Checks.require(raw.length() >= 6, "密码长度不能少于 6 位");
        String salt = Passwords.newSalt();
        return new SysUser(Ids.next("USR"), name, shown, assignedRole,
                Passwords.hash(raw, salt), salt, Instant.now());
    }

    public boolean verifyPassword(String rawPassword) {
        return enabled && Passwords.matches(rawPassword, salt, passwordHash);
    }

    public boolean hasPermission(Permission permission) {
        return enabled && role.has(permission);
    }

    public void changePassword(String oldRawPassword, String newRawPassword) {
        if (!verifyPassword(oldRawPassword)) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "原密码不正确");
        }
        String raw = Checks.requireText(newRawPassword, "新密码");
        Checks.require(raw.length() >= 6, "密码长度不能少于 6 位");
        this.salt = Passwords.newSalt();
        this.passwordHash = Passwords.hash(raw, this.salt);
    }

    public void recordLogin(Instant time) {
        this.lastLoginAt = time == null ? Instant.now() : time;
    }

    public void disable() {
        this.enabled = false;
    }

    public void enable() {
        this.enabled = true;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }

    public String getDisplayName() { return displayName; }
    public Role getRole() { return role; }

    public String getRoleLabel() { return role.getLabel(); }
    public boolean isEnabled() { return enabled; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastLoginAt() { return lastLoginAt; }

    @Override
    public String toString() {
        return displayName + "(" + username + ", " + role.getLabel() + ")";
    }
}
