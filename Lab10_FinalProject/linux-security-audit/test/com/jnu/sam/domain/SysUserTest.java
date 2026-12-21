package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SysUserTest {

    @Test
    void createdUserHasHashedPasswordAndPermissions() {
        SysUser auditor = SysUser.create("auditor", "审计员", Role.AUDITOR, "Audit@123");
        assertTrue(auditor.verifyPassword("Audit@123"));
        assertFalse(auditor.verifyPassword("wrong"));
        assertTrue(auditor.hasPermission(Permission.ALERT_VIEW));
        assertFalse(auditor.hasPermission(Permission.USER_MANAGE));
        assertEquals("安全审计员", auditor.getRoleLabel());
        assertTrue(auditor.isEnabled());
    }

    @Test
    void invalidUserInputIsRejected() {
        assertThrows(BizException.class, () -> SysUser.create("ab", "短名", Role.ADMIN, "Admin@123"));
        assertThrows(BizException.class, () -> SysUser.create("admin", "名", Role.ADMIN, "123"));
        assertThrows(BizException.class, () -> SysUser.create("ad min", "名", Role.ADMIN, "Admin@123"));
        assertThrows(BizException.class, () -> SysUser.create("admin", " ", Role.ADMIN, "Admin@123"));
    }

    @Test
    void disableBlocksVerificationAndPermissions() {
        SysUser admin = SysUser.create("admin", "管理员", Role.ADMIN, "Admin@123");
        admin.disable();
        assertFalse(admin.isEnabled());
        assertFalse(admin.verifyPassword("Admin@123"));
        assertFalse(admin.hasPermission(Permission.ALERT_VIEW));
        admin.enable();
        assertTrue(admin.isEnabled());
        assertTrue(admin.hasPermission(Permission.USER_MANAGE));
    }

    @Test
    void changePasswordRequiresOldPassword() {
        SysUser user = SysUser.create("admin", "管理员", Role.ADMIN, "Admin@123");
        assertThrows(BizException.class, () -> user.changePassword("wrong", "NewPass@123"));
        user.changePassword("Admin@123", "NewPass@123");
        assertFalse(user.verifyPassword("Admin@123"));
        assertTrue(user.verifyPassword("NewPass@123"));
        assertThrows(BizException.class, () -> user.changePassword("NewPass@123", "123"));
    }

    @Test
    void loginTimeIsRecorded() {
        SysUser user = SysUser.create("admin", "管理员", Role.ADMIN, "Admin@123");
        Instant time = Instant.ofEpochMilli(1000L);
        user.recordLogin(time);
        assertEquals(time, user.getLastLoginAt());
        assertNotNull(user.getCreatedAt());
    }
}
