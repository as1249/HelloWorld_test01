package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.Role;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    private UserRepository users;
    private OperationLogRepository operationLogs;
    private AuthService service;
    private SysUser admin;
    private SysUser auditor;

    @BeforeEach
    void setUp() {
        users = new UserRepository();
        operationLogs = new OperationLogRepository();
        service = new AuthService(users, operationLogs);
        admin = users.save(TestSupport.admin());
        auditor = users.save(TestSupport.auditor());
    }

    @Test
    void loginSuccessRecordsLoginAndOperationLog() {
        SysUser user = service.login("admin", "Admin@123", "127.0.0.1");
        assertNotNull(user.getLastLoginAt());
        assertEquals(1, operationLogs.count());
        assertEquals(admin.getId(), user.getId());
    }

    @Test
    void wrongPasswordIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.login("admin", "wrong", "127.0.0.1"));
        assertEquals(ErrorCode.UNAUTHORIZED, ex.getErrorCode());
        assertEquals(1, operationLogs.count());
    }

    @Test
    void unknownUserIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.login("nobody", "whatever", "127.0.0.1"));
        assertEquals(ErrorCode.UNAUTHORIZED, ex.getErrorCode());
        assertEquals(1, operationLogs.count());
    }

    @Test
    void disabledUserIsRejected() {
        admin.disable();
        users.save(admin);
        BizException ex = assertThrows(BizException.class,
                () -> service.login("admin", "Admin@123", "127.0.0.1"));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    void adminCanCreateUserAndAuditorCannot() {
        SysUser created = service.createUser(admin, "newuser", "新用户", Role.AUDITOR, "Pass@123");
        assertEquals("newuser", created.getUsername());
        assertTrue(users.existsByUsername("newuser"));
        assertTrue(created.verifyPassword("Pass@123"));
        assertEquals(1, operationLogs.count());

        BizException duplicate = assertThrows(BizException.class,
                () -> service.createUser(admin, "newuser", "重复", Role.AUDITOR, "Pass@123"));
        assertEquals(ErrorCode.CONFLICT, duplicate.getErrorCode());

        BizException forbidden = assertThrows(BizException.class,
                () -> service.createUser(auditor, "other", "其他", Role.AUDITOR, "Pass@123"));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());
    }

    @Test
    void changePasswordVerifiesOldPassword() {
        BizException wrong = assertThrows(BizException.class,
                () -> service.changePassword(admin, "wrong", "NewPass@123"));
        assertEquals(ErrorCode.UNAUTHORIZED, wrong.getErrorCode());

        service.changePassword(admin, "Admin@123", "NewPass@123");
        assertFalse(admin.verifyPassword("Admin@123"));
        assertTrue(admin.verifyPassword("NewPass@123"));
    }

    @Test
    void permissionChecksFollowRole() {
        AuthService.checkPermission(admin, Permission.USER_MANAGE);
        AuthService.checkPermission(auditor, Permission.ALERT_VIEW);

        BizException anonymous = assertThrows(BizException.class,
                () -> AuthService.checkPermission(null, Permission.ALERT_VIEW));
        assertEquals(ErrorCode.UNAUTHORIZED, anonymous.getErrorCode());

        BizException forbidden = assertThrows(BizException.class,
                () -> AuthService.checkPermission(auditor, Permission.USER_MANAGE));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());

        auditor.disable();
        BizException disabled = assertThrows(BizException.class,
                () -> AuthService.checkPermission(auditor, Permission.ALERT_VIEW));
        assertEquals(ErrorCode.FORBIDDEN, disabled.getErrorCode());
    }

    @Test
    void listUsersIsSortedByUsername() {
        service.createUser(admin, "alpha", "甲", Role.AUDITOR, "Pass@123");
        assertEquals("admin", service.listUsers().get(0).getUsername());
        assertEquals("alpha", service.listUsers().get(1).getUsername());
        assertEquals("auditor", service.listUsers().get(2).getUsername());
        assertTrue(service.findByUsername("ALPHA").isPresent());
    }
}
