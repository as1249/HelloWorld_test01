package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 被监控的 Linux 服务器节点。
 *
 * <p>节点由 Agent 注册并定时上报心跳；超过约定周期未上报心跳时，
 * 由监控服务判定为离线并触发 {@link AlertType#AGENT_OFFLINE} 告警。</p>
 */
public class ServerNode {

    private final String id;
    private final String hostname;
    private final String ip;
    private final String osVersion;
    private final Instant createdAt;
    private final List<String> tags = new ArrayList<String>();
    private String agentVersion;
    private ServerStatus status;
    private Instant lastHeartbeatAt;

    private ServerNode(String id, String hostname, String ip, String osVersion,
                       String agentVersion, ServerStatus status, Instant lastHeartbeatAt, Instant createdAt) {
        this.id = id;
        this.hostname = hostname;
        this.ip = ip;
        this.osVersion = osVersion;
        this.agentVersion = agentVersion;
        this.status = status;
        this.lastHeartbeatAt = lastHeartbeatAt;
        this.createdAt = createdAt;
    }

    public static ServerNode register(String hostname, String ip, String osVersion) {
        String host = Checks.requireText(hostname, "主机名");
        String address = Checks.requireIpv4(ip);
        String os = Checks.requireText(osVersion, "操作系统版本");
        return new ServerNode(Ids.next("SRV"), host, address, os,
                "unknown", ServerStatus.UNKNOWN, null, Instant.now());
    }

    public void heartbeat(String agentVersion, Instant time) {
        this.agentVersion = Checks.requireText(agentVersion, "Agent 版本");
        this.status = ServerStatus.ONLINE;
        this.lastHeartbeatAt = time == null ? Instant.now() : time;
    }

    public void markOffline() {
        this.status = ServerStatus.OFFLINE;
    }

    public boolean isOnline() { return status == ServerStatus.ONLINE; }

    public boolean heartbeatTimeout(Instant now, long timeoutSeconds) {
        return lastHeartbeatAt == null
                || Duration.between(lastHeartbeatAt, now).getSeconds() > timeoutSeconds;
    }

    public void addTag(String tag) {
        if (!Checks.isBlank(tag)) {
            tags.add(tag.trim());
        }
    }

    public String getId() { return id; }
    public String getHostname() { return hostname; }

    public String getIp() { return ip; }
    public String getOsVersion() { return osVersion; }

    public String getAgentVersion() { return agentVersion; }
    public ServerStatus getStatus() { return status; }

    public Instant getLastHeartbeatAt() { return lastHeartbeatAt; }
    public Instant getCreatedAt() { return createdAt; }

    public List<String> getTags() { return Collections.unmodifiableList(tags); }
    public String getEndpoint() { return hostname + " (" + ip + ")"; }

    @Override
    public String toString() {
        return getEndpoint();
    }
}
