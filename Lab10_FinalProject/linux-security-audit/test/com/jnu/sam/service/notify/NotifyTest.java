package com.jnu.sam.service.notify;

import com.jnu.sam.domain.Alert;
import com.jnu.sam.domain.AlertType;
import com.jnu.sam.domain.Severity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotifyTest {

    private static class StubNotifier implements NotificationService {
        private final String name;
        private boolean result;

        StubNotifier(String name, boolean result) {
            this.name = name;
            this.result = result;
        }

        @Override
        public String channel() {
            return name;
        }

        @Override
        public boolean send(NotificationMessage message) {
            return result;
        }
    }

    private NotificationMessage message() {
        return NotificationMessage.of("标题", "内容", Severity.HIGH);
    }

    @Test
    void messageFromAlertContainsAlertInfo() {
        Alert alert = Alert.create(AlertType.LOG_TAMPER, Severity.CRITICAL, "SRV-1", "10.0.0.1",
                "日志被篡改", "detail");
        NotificationMessage message = NotificationMessage.from(alert);
        assertNotNull(message.getId());
        assertEquals(alert.getId(), message.getAlertId());
        assertEquals(Severity.CRITICAL, message.getSeverity());
        assertTrue(message.getTitle().contains("日志篡改"));
        assertTrue(message.getTitle().contains("10.0.0.1"));
        assertTrue(message.getContent().contains("detail"));
        assertTrue(message.getContent().contains(alert.getId()));
        assertNotNull(message.getCreatedAt());
    }

    @Test
    void compositeSucceedsWhenAnyChannelSucceeds() {
        StubNotifier failing = new StubNotifier("失败渠道", false);
        StubNotifier success = new StubNotifier("成功渠道", true);
        CompositeNotifier composite = new CompositeNotifier(Arrays.<NotificationService>asList(failing, success));
        assertTrue(composite.send(message()));
        assertEquals(1, composite.getDeliveredCount());
        assertEquals(0, composite.getFailedCount());
        assertEquals(0, composite.pendingRetry());
        assertTrue(composite.channel().contains("失败渠道"));
        assertTrue(composite.channel().contains("成功渠道"));
    }

    @Test
    void compositeQueuesFailedMessageAndRetries() {
        StubNotifier failing = new StubNotifier("失败渠道", false);
        CompositeNotifier composite = new CompositeNotifier(Collections.<NotificationService>singletonList(failing));
        assertFalse(composite.send(message()));
        assertEquals(1, composite.getFailedCount());
        assertEquals(1, composite.pendingRetry());
        assertEquals(0, composite.retryFailed());
        assertEquals(1, composite.pendingRetry());

        failing.result = true;
        assertEquals(1, composite.retryFailed());
        assertEquals(0, composite.pendingRetry());
        assertEquals(3, composite.getMaxRetry());
    }

    @Test
    void compositeRejectsNullMessageAndEmptyChannels() {
        CompositeNotifier empty = new CompositeNotifier(new ArrayList<NotificationService>());
        assertFalse(empty.send(message()));
        assertFalse(empty.send(null));

        StubNotifier success = new StubNotifier("成功", true);
        CompositeNotifier composite = new CompositeNotifier(Arrays.<NotificationService>asList(success));
        assertFalse(composite.send(null));
        assertTrue(composite.send(message()));
    }

    @Test
    void consoleNotifierHandlesNullAndValidMessages() {
        ConsoleNotifier notifier = new ConsoleNotifier();
        assertEquals("控制台", notifier.channel());
        assertFalse(notifier.send(null));
        assertTrue(notifier.send(message()));
    }

    @Test
    void dingTalkNotifierBuildsExpectedPayload() {
        DingTalkNotifier notifier = new DingTalkNotifier("", true);
        assertEquals("钉钉", notifier.channel());
        assertTrue(notifier.send(message()));
        String payload = notifier.buildPayload(message());
        assertTrue(payload.contains("\"msgtype\":\"text\""));
        assertTrue(payload.contains("\"content\""));
        assertTrue(payload.contains("标题"));
        assertFalse(notifier.send(null));

        NotificationMessage quoted = NotificationMessage.of("含\"引号\"", "第一行\n第二行", Severity.LOW);
        String escaped = notifier.buildPayload(quoted);
        assertTrue(escaped.contains("\\\"引号\\\""));
        assertTrue(escaped.contains("\\n"));
    }

    @Test
    void emailNotifierRequiresRecipients() {
        EmailNotifier empty = new EmailNotifier(Collections.<String>emptyList(), true);
        assertEquals("邮件", empty.channel());
        assertFalse(empty.send(message()));

        EmailNotifier notifier = new EmailNotifier(Arrays.asList("a@example.com", "b@example.com"), true);
        assertTrue(notifier.send(message()));
        assertFalse(notifier.send(null));
    }
}
