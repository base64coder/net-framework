package com.dtc.net.cluster.manager;

import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.core.cluster.registry.RegistryConfig;
import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.core.cluster.registry.ServiceInstance;
import com.dtc.core.cluster.registry.ServiceRegistry;
import com.dtc.net.cluster.rpc.RpcProviderRegistry;
import com.dtc.net.cluster.rpc.RpcServer;
import com.dtc.api.rpc.RpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 集群管理器
 * 负责启动注册中心，并注册本地服务
 */
@Singleton
public class ClusterManager implements StartupHook {
    
    private static final Logger log = LoggerFactory.getLogger(ClusterManager.class);
    
    private final RegistryFactory registryFactory;
    private final RpcProviderRegistry providerRegistry;
    private final RpcServer rpcServer;
    private ServiceRegistry serviceRegistry;
    private boolean isStarted = false;
    
    @Inject
    public ClusterManager(RegistryFactory registryFactory, RpcProviderRegistry providerRegistry, RpcServer rpcServer) {
        this.registryFactory = registryFactory;
        this.providerRegistry = providerRegistry;
        this.rpcServer = rpcServer;
    }
    
    public void start(RegistryConfig config) {
        if (isStarted) {
            return;
        }
        
        log.info("Starting ClusterManager with type: {}", config.getType());
        
        try {
            // 0. Start RPC Server
            int rpcPort = Integer.parseInt(config.getProperties().getOrDefault("rpc.port", "8090"));
            this.rpcServer.start(rpcPort);

            // 1. 启动注册中心客户端
            this.serviceRegistry = registryFactory.createRegistry(config);
            
            // 2. 注册已扫描到的 RPC 服务
            registerLocalServices(config, rpcPort);
            
            isStarted = true;
        } catch (Exception e) {
            log.error("Failed to start ClusterManager", e);
        }
    }
    
    public void stop() {
        if (!isStarted) {
            return;
        }
        rpcServer.stop();
        // TODO: 注销服务，关闭 Registry
        isStarted = false;
    }
    
    @Override
    public void onServerStartup() {
        // Read config from System properties
        RegistryConfig config = new RegistryConfig();
        config.setType(System.getProperty("cluster.registry.type", "raft"));
        config.setAddress(System.getProperty("cluster.registry.address", "127.0.0.1:8888"));
        config.setGroup(System.getProperty("cluster.registry.group", "default_group"));
        config.addProperty("dataPath", System.getProperty("cluster.data.path", "raft_data"));
        config.addProperty("rpc.port", System.getProperty("cluster.rpc.port", "8090"));
        
        start(config);
    }

    @Override
    public void onServerShutdown() {
        stop();
    }
    
    private void registerLocalServices(RegistryConfig config, int rpcPort) {
        String host = getLocalHost();
        
        Map<String, Object> beans = providerRegistry.getServiceBeans();
        for (Map.Entry<String, Object> entry : beans.entrySet()) {
            String serviceName = entry.getKey();
            RpcService metadata = providerRegistry.getMetadata(serviceName);
            
            ServiceInstance instance = new ServiceInstance();
            instance.setServiceId(UUID.randomUUID().toString());
            instance.setServiceName(serviceName);
            instance.setHost(host);
            instance.setPort(rpcPort);
            
            Map<String, String> meta = new HashMap<>();
            meta.put("version", metadata.version());
            meta.put("group", metadata.group());
            meta.put("weight", String.valueOf(metadata.weight()));
            instance.setMetadata(meta);
            
            serviceRegistry.register(instance).whenComplete((v, e) -> {
                if (e != null) {
                    log.error("Failed to register service: " + serviceName, e);
                } else {
                    log.info("Service registered: {} at {}:{}", serviceName, host, rpcPort);
                }
            });
        }
    }
    
    private String getLocalHost() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }
}
