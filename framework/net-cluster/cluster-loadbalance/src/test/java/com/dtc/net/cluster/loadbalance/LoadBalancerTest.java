package com.dtc.net.cluster.loadbalance;

import com.dtc.core.cluster.registry.ServiceInstance;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LoadBalancerTest {

    @Test
    void weightedRoundRobinShouldDistributeAccordingToWeightsSmoothly() {
        ServiceInstance n1 = createInstance("node-1", 9001, "5");
        ServiceInstance n2 = createInstance("node-2", 9002, "2");
        ServiceInstance n3 = createInstance("node-3", 9003, "1");
        List<ServiceInstance> instances = List.of(n1, n2, n3);

        WeightedRoundRobinLoadBalancer lb = new WeightedRoundRobinLoadBalancer();
        Map<String, Integer> counts = new HashMap<>();
        String firstSelected = null;
        boolean interleaved = false;

        for (int i = 0; i < 8; i++) {
            ServiceInstance picked = lb.select(instances);
            assertNotNull(picked);
            counts.merge(picked.getServiceId(), 1, Integer::sum);
            if (i == 0) {
                firstSelected = picked.getServiceId();
            } else if (i < 5 && !picked.getServiceId().equals(firstSelected)) {
                interleaved = true;
            }
        }

        assertEquals(5, counts.get("node-1"));
        assertEquals(2, counts.get("node-2"));
        assertEquals(1, counts.get("node-3"));
        assertTrue(interleaved, "Smooth WRR should interleave selections rather than burst all 5 consecutive hits");
    }

    @Test
    void consistentHashShouldProvideStickyAffinityAndMinimalDisruption() {
        ServiceInstance r1 = createInstance("room-1", 9101, "1");
        ServiceInstance r2 = createInstance("room-2", 9102, "1");
        ServiceInstance r3 = createInstance("room-3", 9103, "1");
        List<ServiceInstance> cluster = List.of(r1, r2, r3);

        ConsistentHashLoadBalancer lb = new ConsistentHashLoadBalancer(160);

        ServiceInstance targetForRoomA = lb.select(cluster, "room-8848");
        assertNotNull(targetForRoomA);
        for (int i = 0; i < 20; i++) {
            assertEquals(targetForRoomA.getServiceId(), lb.select(cluster, "room-8848").getServiceId());
        }

        Map<String, Integer> distribution = new HashMap<>();
        for (int uid = 1000; uid < 1300; uid++) {
            ServiceInstance picked = lb.select(cluster, "uid:" + uid);
            distribution.merge(picked.getServiceId(), 1, Integer::sum);
        }
        assertEquals(3, distribution.size(), "All 3 nodes should receive traffic across 300 keys");
    }

    private static ServiceInstance createInstance(String id, int port, String weight) {
        ServiceInstance instance = new ServiceInstance(id, "room-service", "127.0.0.1", port);
        instance.setMetadata(Map.of("weight", weight));
        return instance;
    }
}
