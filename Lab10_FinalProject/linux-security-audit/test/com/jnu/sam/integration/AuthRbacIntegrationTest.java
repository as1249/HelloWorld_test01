package com.jnu.sam.integration;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.Role;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.SysUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 认证、RBAC 与各业务服务的跨模块权限校验。 */
class AuthRbacIntegrationTest {

    private IntegrationFixture fx;

    @BeforeEach
    void setUp() {
        fx = new IntegrationFixture();
    }

    @Test
    void adminAndAuditorCanLogin() {
        SysUser admin = fx.auth.login("admin", "Admin@123", "127.0.0.1");
        SysUser auditor = fx.auth.login("auditor", "Audit@123", "127.0.0.1");
        assertEquals(Role.ADMIN, admin.getRole());
        assertEquals(Role.AUDITOR, auditor.getRole());
        assertNotNull(admin.getLastLoginAt());
        assertEquals(2, fx.operationLogs.count());
    }

    @Test
    void wrongPasswordAndUnknownUserFail() {
        BizException wrong = assertThrows(BizException.class,
                () -> fx.auth.login("admin", "wrong", "127.0.0.1"));
        assertEquals(ErrorCode.UNAUTHORIZED, wrong.getErrorCode());
        BizException unknown = assertThrows(BizException.class,
                () -> fx.auth.login("nobody", "whatever", "127.0.0.1"));
        assertEquals(ErrorCode.UNAUTHORIZED, unknown.getErrorCode());
        assertEquals(2, fx.operationLogs.count());
    }

    @Test
    void auditorCannotRegisterServerButCanAuditAndBlock() {
        BizException forbidden = assertThrows(BizException.class,
                () -> fx.monitor.registerServer(fx.auditor, "web-01", "10.0.0.1", "CentOS"));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());

        ServerNode node = fx.monitor.registerServer(fx.admin, "web-01", "10.0.0.1", "CentOS");
        fx.monitor.heartbeat(node.getId(), "agent-1.2.0");
        fx.logAudit.initBaseline(node.getId(), "/var/log/secure", "line1", fx.auditor);
        AuditVerifyResult result = fx.logAudit.verify(node.getId(), "/var/log/secure", "line1");
        assertTrue(result.isConsistent());
        BlockRecord record = fx.block.block("203.0.113.9", "扫描", fx.auditor, null);
        assertTrue(fx.firewall.isBlocked(record.getIp()));
    }

    @Test
    void disabledUserCannotLogin() {
        fx.auditor.disable();
        fx.users.save(fx.auditor);
        BizException ex = assertThrows(BizException.class,
                () -> fx.auth.login("auditor", "Audit@123", "127.0.0.1"));
        assertEquals(ErrorCode.FORBIDDEN, ex.getErrorCode());
    }

    @Test
    void adminCreatesAuditorAndNewUserCanLogin() {
        SysUser created = fx.auth.createUser(fx.admin, "newuser", "新审计员", Role.AUDITOR, "Pass@123");
        assertTrue(created.hasPermission(com.jnu.sam.domain.Permission.LOG_AUDIT));
        assertFalse(created.hasPermission(com.jnu.sam.domain.Permission.SERVER_MANAGE));
        SysUser logged = fx.auth.login("newuser", "Pass@123", "127.0.0.1");
        assertEquals("newuser", logged.getUsername());

        BizException forbidden = assertThrows(BizException.class,
                () -> fx.auth.createUser(fx.auditor, "other", "其他", Role.AUDITOR, "Pass@123"));
        assertEquals(ErrorCode.FORBIDDEN, forbidden.getErrorCode());
    }

    @Test
    void anonymousCannotInitializeBaseline() {
        ServerNode node = fx.monitor.registerServer(fx.admin, "web-01", "10.0.0.1", "CentOS");
        BizException ex = assertThrows(BizException.class,
                () -> fx.logAudit.initBaseline(node.getId(), "/var/log/secure", "line1", null));
        assertEquals(ErrorCode.UNAUTHORIZED, ex.getErrorCode());
    }

    @Test
    void loginMarksUserAndWritesAuditTrail() {
        fx.auth.login("auditor", "Audit@123", "192.168.1.10");
        assertTrue(fx.operationLogs.findRecent(5).stream()
                .anyMatch(log -> "LOGIN".equals(log.getAction())));
        assertNotNull(fx.auditor.getLastLoginAt());
    }
}
