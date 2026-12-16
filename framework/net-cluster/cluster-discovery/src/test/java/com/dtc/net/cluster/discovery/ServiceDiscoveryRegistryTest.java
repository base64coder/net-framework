package com.dtc.net.cluster.discovery;

import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.listener.EventListener;
import com.alibaba.nacos.api.naming.listener.NamingEvent;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.dtc.core.bootstrap.config.ConfigurationRefreshRegistry;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.config.ServerConfiguration;
import com.dtc.core.cluster.registry.RegistryConfig;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceListener;
import com.dtc.core.cluster.registry.ServiceRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ServiceDiscoveryRegistryTest {

    @Test
    void inMemoryRegistryShouldRegisterDeregisterFilterByModuleIdAndNotifySubscribers() {
        DiscoveryRegistryFactory factory = new DiscoveryRegistryFactory();
        RegistryConfig defaultConfig = new RegistryConfig();
        defaultConfig.setType("memory");

        ServiceRegistry registry = factory.createRegistry(defaultConfig);
        ServiceDiscovery discovery = factory.createDiscovery(defaultConfig);
        assertSame(registry, discovery);
        assertEquals("memory", registry.getType());

        List<List<ServiceInstance>> notifications = new CopyOnWriteArrayList<>();
        ServiceListener listener = (serviceName, instances) -> notifications.add(instances);
        discovery.subscribe("room-service", listener);

        ServiceInstance room1 = new ServiceInstance("room-node-1", "room-service", "127.0.0.1", 19001);
        room1.setMetadata(Map.of("moduleId", "4", "weight", "5"));

        ServiceInstance room2 = new ServiceInstance("room-node-2", "room-service", "127.0.0.1", 19002);
        room2.setMetadata(Map.of("moduleId", "4", "weight", "3"));

        ServiceInstance lobby1 = new ServiceInstance("lobby-node-1", "lobby-service", "127.0.0.1", 18001);
        lobby1.setMetadata(Map.of("moduleId", "2"));

        registry.register(room1).join();
        registry.register(room2).join();
        registry.register(lobby1).join();

        assertEquals(2, discovery.getInstances("room-service").join().size());
        assertEquals(2, discovery.getServices().join().size());

        InMemoryServiceRegistry inMemory = (InMemoryServiceRegistry) registry;
        List<ServiceInstance> module4Nodes = inMemory.getInstancesByModuleId(4).join();
        assertEquals(2, module4Nodes.size());
        assertEquals(1, discovery.getInstances("module:2").join().size());
        assertEquals("lobby-node-1", discovery.getInstances("module:2").join().get(0).getServiceId());

        assertEquals(2, notifications.size());
        assertEquals(1, notifications.get(0).size());
        assertEquals(2, notifications.get(1).size());

        registry.deregister(room1).join();
        assertEquals(1, discovery.getInstances("room-service").join().size());
        assertEquals("room-node-2", discovery.getInstances("room-service").join().get(0).getServiceId());
        assertEquals(3, notifications.size());
        assertEquals(1, notifications.get(2).size());

        discovery.unsubscribe("room-service", listener);
        registry.deregister(room2).join();
        assertEquals(0, discovery.getInstances("room-service").join().size());
        assertEquals(3, notifications.size(), "Unsubscribed listener should not receive further updates");
    }

    @Test
    void nacosServiceRegistryShouldBridgeNamingServiceAndNotifyEventListener() throws Exception {
        NamingService namingService = mock(NamingService.class);
        NacosServiceRegistry registry = new NacosServiceRegistry(namingService, "GAME_GROUP");

        ServiceInstance instance = new ServiceInstance("gate-1", "gateway-service", "10.0.0.10", 9090);
        instance.setMetadata(Map.of("moduleId", "1", "weight", "2"));
        registry.register(instance).join();

        verify(namingService).registerInstance(eq("gateway-service"), eq("GAME_GROUP"), any(Instance.class));

        List<List<ServiceInstance>> updates = new CopyOnWriteArrayList<>();
        registry.subscribe("gateway-service", (svc, list) -> updates.add(list));

        ArgumentCaptor<EventListener> captor = ArgumentCaptor.forClass(EventListener.class);
        verify(namingService).subscribe(eq("gateway-service"), eq("GAME_GROUP"), captor.capture());

        Instance nacosInst = new Instance();
        nacosInst.setInstanceId("gate-1");
        nacosInst.setIp("10.0.0.10");
        nacosInst.setPort(9090);
        nacosInst.setHealthy(true);
        nacosInst.setEnabled(true);
        nacosInst.setMetadata(Map.of("moduleId", "1"));

        captor.getValue().onEvent(new NamingEvent("gateway-service", List.of(nacosInst)));

        assertEquals(1, updates.size());
        assertEquals(1, updates.get(0).size());
        assertEquals("10.0.0.10", registry.getInstances("gateway-service").join().get(0).getHost());

        registry.deregister(instance).join();
        verify(namingService).deregisterInstance("gateway-service", "GAME_GROUP", "10.0.0.10", 9090);
    }

    @Test
    void nacosConfigRefresherShouldFlattenYamlAndTriggerReloadConfiguration() throws Exception {
        ConfigService configService = mock(ConfigService.class);
        when(configService.getConfig("gateway.yml", "DEFAULT_GROUP", 5000L))
                .thenReturn("gateway:\n  rateLimit: 5000\n");

        AtomicInteger refreshCount = new AtomicInteger();
        ConfigurationRefreshRegistry refreshRegistry = new ConfigurationRefreshRegistry();
        refreshRegistry.register(refreshCount::incrementAndGet);
        ServerConfiguration serverConfig = ServerConfiguration.builder().serverName("test-gateway").build();
        ConfigurationService configServiceCore = new ConfigurationService(serverConfig, refreshRegistry);
        int baselineRefreshes = refreshCount.get();

        NacosConfigRefresher refresher = new NacosConfigRefresher(configService, configServiceCore);
        refresher.watch("gateway.yml", "DEFAULT_GROUP");
        assertEquals("5000", configServiceCore.getConfiguration("gateway.rateLimit"));

        ArgumentCaptor<Listener> listenerCaptor = ArgumentCaptor.forClass(Listener.class);
        verify(configService).addListener(eq("gateway.yml"), eq("DEFAULT_GROUP"), listenerCaptor.capture());

        listenerCaptor.getValue().receiveConfigInfo("gateway:\n  rateLimit: 8000\n");
        assertEquals("8000", configServiceCore.getConfiguration("gateway.rateLimit"));
        assertEquals(baselineRefreshes + 1, refreshCount.get(), "Dynamic Nacos update must trigger ConfigurationService.reloadConfiguration()");
    }
}
