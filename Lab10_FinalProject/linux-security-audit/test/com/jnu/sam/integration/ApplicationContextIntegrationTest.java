package com.jnu.sam.integration;

import com.jnu.sam.app.ApplicationContext;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.SysUser;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证 ApplicationContext 的真实装配：种子账号、规则、服务与报表。 */
class ApplicationContextIntegrationTest {

    @Test
    void bootstrapWiresAllModulesAndSeedsData() {
        ApplicationContext context = ApplicationContext.bootstrap();
        assertEquals(2, context.getAuthService().listUsers().size());
        assertEquals(3, context.getRules().findEnabled().size());

        SysUser admin = context.getAuthService().login("admin", "Admin@123", "127.0.0.1");
        SysUser auditor = context.getAuthService().login("auditor", "Audit@123", "127.0.0.1");
        assertNotNull(admin);
        assertNotNull(auditor);

        ServerNode node = context.getMonitorService()
                .registerServer(admin, "web-01", "10.0.0.11", "CentOS 7.9");
        context.getMonitorService().heartbeat(node.getId(), "agent-1.2.0");
        context.getMonitorService().upload(node.getId(), 40, 50, 60, 1.0, 100, 100);

        assertTrue(context.getNotifier().channel().contains("控制台"));
        assertTrue(context.getFirewall().name().contains("Mock"));
        assertEquals(0, context.getReportService().generate(LocalDate.now(), LocalDate.now()).getTotalAlerts());
        assertTrue(context.getDashboardService().render().contains("监控节点：1 个"));
    }

    @Test
    void bootstrapStartsWithEmptyOperationalData() {
        ApplicationContext context = ApplicationContext.bootstrap();
        assertEquals(0, context.getMonitorService().countServers());
        assertEquals(0, context.getAlertService().countOpen());
        assertEquals(0, context.getReportService().generate(7).getTotalAlerts());
        assertTrue(context.getDashboardService().render().contains("暂无告警"));
    }
}
