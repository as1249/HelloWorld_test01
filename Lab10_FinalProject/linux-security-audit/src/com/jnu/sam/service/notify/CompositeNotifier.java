package com.jnu.sam.service.notify;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * 组合通知器。
 *
 * <p>按渠道顺序依次发送，任一渠道成功即视为通知成功；全部失败的消息进入
 * 重试队列，由定时任务调用 {@link #retryFailed()} 补发，对应概设中
 * 「推送失败进入重试队列」的设计。</p>
 */
public class CompositeNotifier implements NotificationService {

    private static final int MAX_RETRY = 3;

    private final List<NotificationService> delegates;
    private final Queue<RetryEntry> retryQueue = new LinkedList<RetryEntry>();
    private int deliveredCount;
    private int failedCount;

    public CompositeNotifier(List<NotificationService> delegates) {
        this.delegates = Collections.unmodifiableList(new ArrayList<NotificationService>(delegates));
    }

    @Override
    public String channel() {
        StringBuilder buffer = new StringBuilder("组合渠道(");
        for (int i = 0; i < delegates.size(); i++) {
            if (i > 0) {
                buffer.append('/');
            }
            buffer.append(delegates.get(i).channel());
        }
        return buffer.append(')').toString();
    }

    @Override
    public boolean send(NotificationMessage message) {
        if (message == null || delegates.isEmpty()) {
            return false;
        }
        int success = 0;
        for (NotificationService delegate : delegates) {
            try {
                if (delegate.send(message)) {
                    success++;
                }
            } catch (RuntimeException e) {
                System.err.println("[通知] 渠道 " + delegate.channel() + " 发送异常：" + e.getMessage());
            }
        }
        if (success > 0) {
            deliveredCount++;
            return true;
        }
        failedCount++;
        if (retryQueue.size() < 100) {
            retryQueue.offer(new RetryEntry(message));
        }
        return false;
    }

    public int retryFailed() {
        int recovered = 0;
        int size = retryQueue.size();
        for (int i = 0; i < size; i++) {
            RetryEntry entry = retryQueue.poll();
            if (entry == null) {
                break;
            }
            boolean sent = false;
            for (NotificationService delegate : delegates) {
                try {
                    if (delegate.send(entry.message)) {
                        sent = true;
                        break;
                    }
                } catch (RuntimeException ignored) {
                    // 单个渠道异常不影响其他渠道重试
                }
            }
            if (sent) {
                recovered++;
            } else if (entry.attempts < MAX_RETRY) {
                entry.attempts++;
                retryQueue.offer(entry);
            }
        }
        return recovered;
    }

    public int pendingRetry() {
        return retryQueue.size();
    }

    public int getDeliveredCount() { return deliveredCount; }
    public int getFailedCount() { return failedCount; }

    public int getMaxRetry() { return MAX_RETRY; }

    /** 重试队列条目：记录消息与已重试次数，超过上限后放弃。 */
    private static final class RetryEntry {
        private final NotificationMessage message;
        private int attempts;

        private RetryEntry(NotificationMessage message) {
            this.message = message;
        }
    }
}
