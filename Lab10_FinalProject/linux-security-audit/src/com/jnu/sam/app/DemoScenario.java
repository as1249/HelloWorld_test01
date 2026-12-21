package com.jnu.sam.app;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.TimeUtils;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.AuditVerifyResult;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.domain.TamperAlert;
import com.jnu.sam.util.HashUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * 端到端演示场景。
 *
 * <p>以脚本方式串起「登录 → 节点注册 → 指标上报 → 基线建立 → 篡改检测 →
 * 一键阻断 → 报表导出」的完整链路，并对关键结果做断言，可作为冒烟测试使用。</p>
 */
public class DemoScenario {

    private final ApplicationContext context;

    public DemoScenario(ApplicationContext context) {
        this.context = context;
    }

    public void run() {
        banner();
        SysUser admin = context.getAuthService().login("admin", "Admin@123", "127.0.0.1");
        SysUser auditor = context.getAuthService().login("auditor", "Audit@123", "127.0.0.1");

        section("1. 注册被监控节点");
        ServerNode web = context.getMonitorService()
                .registerServer(admin, "web-01", "10.0.0.11", "CentOS 7.9");
        ServerNode db = context.getMonitorService()
                .registerServer(admin, "db-01", "10.0.0.21", "Ubuntu 22.04");
        context.getMonitorService().heartbeat(web.getId(), "agent-1.2.0");
        context.getMonitorService().heartbeat(db.getId(), "agent-1.2.0");
        System.out.println("已注册节点：" + web.getEndpoint() + " / " + db.getEndpoint());
        check(context.getMonitorService().countServers() == 2, "节点注册数量应为 2");

        section("2. 上报监控指标并触发阈值告警");
        context.getMonitorService().upload(web.getId(), 42.5, 55.2, 47.8, 1.2, 3200, 1800);
        context.getMonitorService().upload(db.getId(), 93.6, 88.4, 71.0, 6.4, 8800, 5300);
        System.out.println("web-01 指标已上报（正常区间）");
        System.out.println("db-01 指标已上报（CPU 93.6%，超过 85% 阈值）");
        check(context.getAlertService().countOpen() >= 1, "应至少产生一条资源告警");

        section("3. 为日志文件建立哈希基线");
        String secureLog = "Dec 07 09:01:22 web-01 sshd[1201]: Accepted password for deploy from 10.0.0.5\n"
                + "Dec 07 09:03:10 web-01 sshd[1215]: Accepted publickey for ops from 10.0.0.8\n"
                + "Dec 07 09:10:44 web-01 sudo: deploy : TTY=pts/0 ; PWD=/opt/app ; COMMAND=/bin/systemctl restart app";
        LogSnapshot baseline = context.getLogAuditService()
                .initBaseline(web.getId(), "/var/log/secure", secureLog, auditor);
        System.out.println("基线快照：" + baseline.getId());
        System.out.println("内容摘要：" + HashUtils.shortHash(baseline.getContentHash()));
        System.out.println("链哈希  ：" + HashUtils.shortHash(baseline.getChainHash()));

        section("4. 校验未篡改日志");
        AuditVerifyResult first = context.getLogAuditService()
                .verify(web.getId(), "/var/log/secure", secureLog);
        System.out.println("校验结论：" + first.getMessage());
        check(first.isConsistent(), "原始日志应与基线一致");

        section("5. 模拟攻击者篡改日志并再次校验");
        String tampered = secureLog
                + "\nDec 07 03:14:07 web-01 sshd[1900]: Accepted password for root from 203.0.113.9";
        AuditVerifyResult tamperedResult = context.getLogAuditService()
                .verify(web.getId(), "/var/log/secure", tampered);
        System.out.println("校验结论：" + tamperedResult.getMessage());
        System.out.println("期望摘要：" + tamperedResult.getExpectedHash());
        System.out.println("实际摘要：" + tamperedResult.getActualHash());
        check(!tamperedResult.isConsistent(), "篡改后的日志不应通过校验");
        check(tamperedResult.getAlertId() != null, "篡改应生成告警");

        Alert tamperAlert = context.getAlertService().require(tamperedResult.getAlertId());
        check(tamperAlert instanceof TamperAlert, "告警类型应为 TamperAlert");
        TamperAlert detail = (TamperAlert) tamperAlert;
        System.out.println("告警编号：" + detail.getId() + "，级别：" + detail.getSeverity().getLabel());
        System.out.println("涉及文件：" + detail.getFilePath());
        System.out.println("来源 IP  ：" + detail.getSourceIp());

        section("6. 一键阻断攻击源 IP（扩展用例）");
        BlockRecord block = context.getBlockService().blockAlertSource(tamperAlert.getId(), auditor);
        System.out.println("阻断记录：" + block.getId() + "，防火墙规则：" + block.getFirewallRuleId());
        System.out.println("规则有效期至：" + TimeUtils.format(block.getExpireAt()));
        check(context.getBlockService().isBlocked(tamperAlert.getSourceIp()), "来源 IP 应处于阻断状态");

        section("7. 校验哈希链完整性");
        boolean chainValid = context.getLogAuditService()
                .verifyChain(web.getId(), "/var/log/secure");
        System.out.println("哈希链校验结果：" + (chainValid ? "完整" : "断裂"));
        check(chainValid, "正常流程下哈希链应保持完整");
        int historySize = context.getLogAuditService()
                .history(web.getId(), "/var/log/secure").size();
        System.out.println("快照数量：" + historySize + "（1 条基线 + " + (historySize - 1) + " 条校验捕获）");

        section("8. 恢复原始日志后复验");
        AuditVerifyResult restored = context.getLogAuditService()
                .verify(web.getId(), "/var/log/secure", secureLog);
        System.out.println("校验结论：" + restored.getMessage());
        check(restored.isConsistent(), "恢复原始内容后应重新与基线一致");

        section("9. 生成并导出审计报表");
        AuditReport report = context.getReportService().generate(30);
        System.out.println(report.getOverview());
        try {
            List<Path> files = context.getReportService()
                    .export(report, Paths.get("output"));
            for (Path file : files) {
                System.out.println("已导出：" + file.toAbsolutePath());
            }
            check(!files.isEmpty(), "报表文件应导出成功");
        } catch (IOException e) {
            throw new IllegalStateException("报表导出失败", e);
        }

        section("10. 权限校验（RBAC）");
        try {
            context.getMonitorService().registerServer(auditor, "hack-01", "10.0.0.99", "CentOS 7");
            throw new IllegalStateException("审计员不应具备节点注册权限");
        } catch (BizException e) {
            System.out.println("预期内拒绝：" + e.getMessage() + "（权限点 " + Permission.SERVER_MANAGE.name() + "）");
        }

        section("11. 安全运营看板");
        System.out.println(context.getDashboardService().render());

        System.out.println();
        System.out.println("演示完成：所有断言通过，核心链路运行正常。");
    }

    private void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("断言失败：" + message);
        }
        System.out.println("[OK] " + message);
    }

    private void section(String title) {
        System.out.println();
        System.out.println("──────── " + title + " ────────");
    }

    private void banner() {
        System.out.println("============================================================");
        System.out.println("  Linux 服务器安全监控与审计平台 · 核心模块演示");
        System.out.println("  实验六：编码规范与模块化编程（Java / 无第三方依赖）");
        System.out.println("============================================================");
    }
}
