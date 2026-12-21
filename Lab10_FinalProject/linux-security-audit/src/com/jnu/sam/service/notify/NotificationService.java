package com.jnu.sam.service.notify;

/**
 * 告警通知渠道抽象。
 *
 * <p>新增渠道（企业微信、短信、Syslog）只需实现本接口并注册到
 * {@link CompositeNotifier}，符合开闭原则。</p>
 */
public interface NotificationService {

    String channel();

    boolean send(NotificationMessage message);
}
