package com.jnu.sam;

import com.jnu.sam.domain.Role;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.service.notify.NotificationMessage;
import com.jnu.sam.service.notify.NotificationService;

/** 测试公共数据与替身。 */
public final class TestSupport {

    private TestSupport() {
    }

    public static SysUser admin() {
        return SysUser.create("admin", "管理员", Role.ADMIN, "Admin@123");
    }

    public static SysUser auditor() {
        return SysUser.create("auditor", "审计员", Role.AUDITOR, "Audit@123");
    }

    /** 不做任何输出、总是成功的通知渠道，用于隔离告警通知。 */
    public static NotificationService noopNotifier() {
        return new NotificationService() {
            @Override
            public String channel() {
                return "noop";
            }

            @Override
            public boolean send(NotificationMessage message) {
                return true;
            }
        };
    }
}
