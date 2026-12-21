package com.jnu.sam.service.firewall;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.TimeUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 模拟防火墙网关。
 *
 * <p>不再调用真实系统命令，而是维护一份内存规则表，并打印等价的
 * {@code iptables} 命令，便于在 Windows 开发机上演示阻断流程。</p>
 */
public class MockFirewallGateway implements FirewallGateway {

    private final Map<String, Rule> rules = new LinkedHashMap<String, Rule>();
    private final AtomicInteger sequence = new AtomicInteger(0);

    @Override
    public String name() {
        return "MockFirewall(iptables)";
    }

    @Override
    public synchronized String block(String ip, long durationSeconds) {
        String address = Checks.requireIpv4(ip);
        String ruleId = String.format("IPT-%04d", Integer.valueOf(sequence.incrementAndGet()));
        Instant expireAt = durationSeconds > 0 ? Instant.now().plusSeconds(durationSeconds) : null;
        rules.put(ruleId, new Rule(address, Instant.now(), expireAt));
        System.out.println("[防火墙] 执行：iptables -I INPUT -s " + address + " -j DROP  (规则 " + ruleId + ")");
        return ruleId;
    }

    @Override
    public synchronized boolean unblock(String ruleId) {
        Rule removed = rules.remove(ruleId);
        if (removed == null) {
            return false;
        }
        System.out.println("[防火墙] 执行：iptables -D INPUT -s " + removed.ip + " -j DROP  (规则 " + ruleId + ")");
        return true;
    }

    @Override
    public synchronized boolean isBlocked(String ip) {
        Instant now = Instant.now();
        for (Rule rule : rules.values()) {
            if (rule.ip.equals(ip) && rule.activeAt(now)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public synchronized List<String> listRules() {
        Instant now = Instant.now();
        List<String> result = new ArrayList<String>();
        for (Map.Entry<String, Rule> entry : rules.entrySet()) {
            Rule rule = entry.getValue();
            if (rule.activeAt(now)) {
                String expiry = rule.expireAt == null ? "永久" : TimeUtils.format(rule.expireAt);
                result.add(entry.getKey() + " -> DROP " + rule.ip + "（到期：" + expiry + "）");
            }
        }
        return result;
    }

    private static final class Rule {
        private final String ip;
        private final Instant createdAt;
        private final Instant expireAt;

        private Rule(String ip, Instant createdAt, Instant expireAt) {
            this.ip = ip;
            this.createdAt = createdAt;
            this.expireAt = expireAt;
        }

        private boolean activeAt(Instant now) {
            return expireAt == null || now.isBefore(expireAt);
        }

        @SuppressWarnings("unused")
        private Instant getCreatedAt() {
            return createdAt;
        }
    }
}
