package com.jnu.sam.service;

import com.jnu.sam.common.BizException;
import com.jnu.sam.common.Checks;
import com.jnu.sam.common.ErrorCode;
import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertStatus;
import com.jnu.sam.domain.Permission;
import com.jnu.sam.domain.Severity;
import com.jnu.sam.domain.SysUser;
import com.jnu.sam.repository.AlertRepository;
import com.jnu.sam.repository.OperationLogRepository;
import com.jnu.sam.domain.OperationLog;
import com.jnu.sam.service.notify.NotificationMessage;
import com.jnu.sam.service.notify.NotificationService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 告警服务。
 *
 * <p>负责告警的创建、通知、查询与状态流转。创建告警时按严重级别决定是否
 * 立即通知：中危及以上才推送，避免低危噪声淹没审计员。</p>
 */
public class AlertService {

    private static final Comparator<Alert> BY_SEVERITY_THEN_TIME = new Comparator<Alert>() {
        @Override
        public int compare(Alert left, Alert right) {
            int bySeverity = Integer.compare(right.getSeverity().getWeight(), left.getSeverity().getWeight());
            if (bySeverity != 0) {
                return bySeverity;
            }
            return right.getCreatedAt().compareTo(left.getCreatedAt());
        }
    };

    private final AlertRepository alerts;
    private final NotificationService notifier;
    private final OperationLogRepository operationLogs;

    public AlertService(AlertRepository alerts, NotificationService notifier,
                        OperationLogRepository operationLogs) {
        this.alerts = alerts;
        this.notifier = notifier;
        this.operationLogs = operationLogs;
    }

    public Alert raise(Alert alert) {
        Checks.requireNotNull(alert, "告警");
        alerts.save(alert);
        if (alert.getSeverity().atLeast(Severity.MEDIUM)) {
            notifier.send(NotificationMessage.from(alert));
        }
        return alert;
    }

    public List<Alert> listOpen() {
        List<Alert> result = new ArrayList<Alert>();
        for (Alert alert : alerts.findAll()) {
            if (alert.isOpen()) {
                result.add(alert);
            }
        }
        Collections.sort(result, BY_SEVERITY_THEN_TIME);
        return result;
    }

    public List<Alert> listAll() {
        return alerts.findRecent(Integer.MAX_VALUE);
    }

    public List<Alert> listRecent(int limit) {
        return alerts.findRecent(limit);
    }

    public List<Alert> listByStatus(AlertStatus status) {
        return alerts.findByStatus(status);
    }

    public Alert require(String alertId) {
        return alerts.findById(Checks.requireText(alertId, "告警编号"))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "告警不存在：" + alertId));
    }

    public Alert acknowledge(String alertId, SysUser operator) {
        AuthService.checkPermission(operator, Permission.ALERT_HANDLE);
        Alert alert = require(alertId);
        alert.acknowledge(operator);
        alerts.save(alert);
        operationLogs.save(OperationLog.of(operator, "ACK_ALERT", "ALERT", alert.getId(),
                "确认告警：" + alert.getTitle()));
        return alert;
    }

    public Alert resolve(String alertId, SysUser operator, String note) {
        AuthService.checkPermission(operator, Permission.ALERT_HANDLE);
        Alert alert = require(alertId);
        alert.resolve(operator, note);
        alerts.save(alert);
        operationLogs.save(OperationLog.of(operator, "RESOLVE_ALERT", "ALERT", alert.getId(),
                "解决告警：" + alert.getTitle() + "，说明：" + note));
        return alert;
    }

    public Alert ignore(String alertId, SysUser operator, String note) {
        AuthService.checkPermission(operator, Permission.ALERT_HANDLE);
        Alert alert = require(alertId);
        alert.ignore(operator, note);
        alerts.save(alert);
        operationLogs.save(OperationLog.of(operator, "IGNORE_ALERT", "ALERT", alert.getId(),
                "忽略告警：" + alert.getTitle() + "，原因：" + note));
        return alert;
    }

    public int countOpen() {
        return alerts.countOpen();
    }

    public int countAll() {
        return (int) alerts.count();
    }

    public int countBySeverity(Severity severity) {
        int count = 0;
        for (Alert alert : alerts.findAll()) {
            if (alert.getSeverity() == severity) {
                count++;
            }
        }
        return count;
    }

    public int retryFailedNotifications() {
        if (notifier instanceof com.jnu.sam.service.notify.CompositeNotifier) {
            return ((com.jnu.sam.service.notify.CompositeNotifier) notifier).retryFailed();
        }
        return 0;
    }

    public String notifierChannel() {
        return notifier.channel();
    }
}
