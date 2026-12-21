package com.jnu.sam.domain;

/**
 * 服务器节点在线状态。
 */
public enum ServerStatus {

    ONLINE("在线"),
    OFFLINE("离线"),
    UNKNOWN("未知");

    private final String label;

    ServerStatus(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
