package com.jnu.sam.service;

import com.jnu.sam.TestSupport;
import com.jnu.sam.common.BizException;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.AuditReport;
import com.jnu.sam.domain.BlockRecord;
import com.jnu.sam.domain.LogSnapshot;
import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.domain.TamperAlert;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.BlockRecordRepository;
import com.jnu.sam.repository.LogSnapshotRepository;
import com.jnu.sam.repository.ServerNodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportServiceTest {

    private AlertRepository alerts;
    private LogSnapshotRepository snapshots;
    private BlockRecordRepository blocks;
    private ServerNodeRepository servers;
    private ReportService service;
    private ServerNode node;
    private SysUser auditor;

    @BeforeEach
    void setUp() {
        alerts = new AlertRepository();
        snapshots = new LogSnapshotRepository();
        blocks = new BlockRecordRepository();
        servers = new ServerNodeRepository();
        service = new ReportService(alerts, snapshots, blocks, servers);
        node = ServerNode.register("web-01", "10.0.0.1", "CentOS 7.9");
        servers.save(node);
        auditor = TestSupport.auditor();
    }

    private void seedData() {
        TamperAlert tamper = TamperAlert.create(node.getId(), node.getIp(), "/var/log/secure",
                "expected", "actual", "SNAP-1", Severity.CRITICAL);
        alerts.save(tamper);

        Alert cpu = Alert.create(AlertType.METRIC_CPU, Severity.HIGH, node.getId(), node.getIp(),
                "CPU 超限", "detail");
        cpu.acknowledge(auditor);
        alerts.save(cpu);

        LogSnapshot baseline = LogSnapshot.createBaseline(node.getId(), "/var/log/secure", "v1", "U1");
        snapshots.save(baseline);
        snapshots.save(LogSnapshot.createCapture(node.getId(), "/var/log/secure", "v1", baseline, "U2"));

        blocks.save(BlockRecord.create("203.0.113.9", "扫描", auditor, tamper.getId(), "IPT-0001", 3600));
    }

    @Test
    void generateAggregatesAlertsAndSnapshots() {
        seedData();
        LocalDate today = LocalDate.now();
        AuditReport report = service.generate(today, today);
        assertEquals(2, report.getTotalAlerts());
        assertEquals(2, report.getOpenAlerts());
        assertEquals(2, report.getCriticalAlerts());
        assertEquals(1, report.getTamperAlerts());
        assertEquals(1, report.getBlockedIps());
        assertEquals(2, report.getSnapshotCount());
        assertEquals(0, report.getChainBroken());
        assertEquals(100.0D, report.getIntegrityRate(), 0.01D);
        assertEquals(1, report.getSeverityCounts().get(Severity.HIGH));
        assertEquals(1, report.getSeverityCounts().get(Severity.CRITICAL));
        assertTrue(report.getTopServers().contains("web-01(2)"));
        assertTrue(report.getAvgAckMinutes() >= 0D);
        assertTrue(report.getOverview().contains("告警总数：2"));
    }

    @Test
    void htmlAndCsvContainCoreMetrics() {
        seedData();
        AuditReport report = service.generate(LocalDate.now(), LocalDate.now());
        String html = service.toHtml(report);
        assertTrue(html.contains("Linux 服务器安全审计报表"));
        assertTrue(html.contains("日志篡改告警"));
        assertTrue(html.contains("100.0%"));
        assertTrue(html.contains("web-01(2)"));

        String csv = service.toCsv(report);
        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("告警总数,2"));
        assertTrue(csv.contains("严重告警,1"));
    }

    @Test
    void exportWritesHtmlAndCsv(@TempDir Path dir) throws Exception {
        seedData();
        AuditReport report = service.generate(LocalDate.now(), LocalDate.now());
        List<Path> files = service.export(report, dir);
        assertEquals(2, files.size());
        assertTrue(Files.exists(files.get(0)));
        assertTrue(Files.exists(files.get(1)));
        assertTrue(Files.size(files.get(0)) > 0);
        assertTrue(Files.size(files.get(1)) > 0);
        String html = new String(Files.readAllBytes(files.get(0)), StandardCharsets.UTF_8);
        assertTrue(html.contains("核心指标"));
    }

    @Test
    void invalidDateRangeIsRejected() {
        BizException ex = assertThrows(BizException.class,
                () -> service.generate(LocalDate.now(), LocalDate.now().minusDays(1)));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
    }

    @Test
    void daysShortcutWorks() {
        seedData();
        AuditReport report = service.generate(0);
        assertEquals(LocalDate.now(), report.getPeriodEnd());
        assertEquals(LocalDate.now(), report.getPeriodStart());
        assertEquals(2, report.getTotalAlerts());
    }

    @Test
    void brokenChainIsCountedInIntegrityRate() {
        seedData();
        LogSnapshot baseline = snapshots.findLatestBaseline(node.getId(), "/var/log/secure").get();
        snapshots.deleteById(baseline.getId());
        AuditReport report = service.generate(LocalDate.now(), LocalDate.now());
        assertEquals(1, report.getSnapshotCount());
        assertEquals(1, report.getChainBroken());
        assertEquals(0.0D, report.getIntegrityRate(), 0.01D);
    }

    @Test
    void emptyPeriodRendersPlaceholders() {
        AuditReport report = service.generate(LocalDate.now(), LocalDate.now());
        assertEquals(0, report.getTotalAlerts());
        assertTrue(report.getTopServers().isEmpty());
        assertTrue(service.toHtml(report).contains("本期无告警记录"));
        assertTrue(service.toCsv(report).contains("告警总数,0"));
        assertFalse(report.getOverview().isEmpty());
    }
}
