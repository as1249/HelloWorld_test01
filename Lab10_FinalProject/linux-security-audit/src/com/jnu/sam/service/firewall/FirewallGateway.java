package com.jnu.sam.service.firewall;

import java.util.List;

/**
 * 防火墙网关抽象。
 *
 * <p>隔离「业务决策」与「底层命令执行」：审计员点击阻断后，服务层只调用
 * 本接口；真实环境可实现为 iptables / firewalld / 云安全组适配器，
 * 演示环境使用 {@link MockFirewallGateway}。</p>
 */
public interface FirewallGateway {

    String name();

    String block(String ip, long durationSeconds);

    boolean unblock(String ruleId);

    boolean isBlocked(String ip);

    List<String> listRules();
}
