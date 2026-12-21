package com.jnu.sam.domain;

import com.jnu.sam.common.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerNodeTest {

    @Test
    void registerSetsUnknownStatusAndEndpoint() {
        ServerNode node = ServerNode.register("web-01", "10.0.0.1", "CentOS 7.9");
        assertEquals("web-01", node.getHostname());
        assertEquals("10.0.0.1", node.getIp());
        assertEquals(ServerStatus.UNKNOWN, node.getStatus());
        assertFalse(node.isOnline());
        assertEquals("web-01 (10.0.0.1)", node.getEndpoint());
        assertTrue(node.getTags().isEmpty());
    }

    @Test
    void heartbeatAndTimeout() {
        ServerNode node = ServerNode.register("web-01", "10.0.0.1", "CentOS");
        node.heartbeat("agent-1.2.0", Instant.now().minusSeconds(120));
        assertTrue(node.isOnline());
        assertEquals("agent-1.2.0", node.getAgentVersion());
        assertTrue(node.heartbeatTimeout(Instant.now(), 60));
        assertFalse(node.heartbeatTimeout(Instant.now(), 3600));
        node.markOffline();
        assertEquals(ServerStatus.OFFLINE, node.getStatus());
    }

    @Test
    void tagsAreCollectedButImmutableFromOutside() {
        ServerNode node = ServerNode.register("web-01", "10.0.0.1", "CentOS");
        node.addTag("web");
        node.addTag(" ");
        node.addTag("生产");
        assertEquals(2, node.getTags().size());
        assertThrows(UnsupportedOperationException.class, () -> node.getTags().add("x"));
    }

    @Test
    void invalidIpIsRejected() {
        assertThrows(BizException.class, () -> ServerNode.register("web-01", "999.1.1.1", "CentOS"));
        assertThrows(BizException.class, () -> ServerNode.register(" ", "10.0.0.1", "CentOS"));
    }
}
