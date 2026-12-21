package com.jnu.sam.repository;

import com.jnu.sam.domain.ServerNode;
import com.jnu.sam.domain.ServerStatus;

import java.util.List;
import java.util.Optional;

/**
 * 服务器节点仓储。
 */
public class ServerNodeRepository extends AbstractInMemoryRepository<ServerNode> {

    public ServerNodeRepository() {
        super(ServerNode::getId);
    }

    public Optional<ServerNode> findByIp(String ip) {
        if (ip == null) {
            return Optional.empty();
        }
        for (ServerNode node : findAll()) {
            if (node.getIp().equals(ip.trim())) {
                return Optional.of(node);
            }
        }
        return Optional.empty();
    }

    public Optional<ServerNode> findByHostname(String hostname) {
        if (hostname == null) {
            return Optional.empty();
        }
        for (ServerNode node : findAll()) {
            if (node.getHostname().equalsIgnoreCase(hostname.trim())) {
                return Optional.of(node);
            }
        }
        return Optional.empty();
    }

    public List<ServerNode> findByStatus(ServerStatus status) {
        return filter(node -> node.getStatus() == status);
    }

    public long countByStatus(ServerStatus status) {
        return findByStatus(status).size();
    }
}
