package com.dtc.net.cluster.discovery;

import com.dtc.core.cluster.registry.RegistryConfig;
import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceRegistry;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 统一注册中心与服务发现工厂
 * {@code config.getType()} 为 {@code "nacos"} 时创建/复用 {@link NacosServiceRegistry}；
 * 为 {@code "memory"} 或缺省时返回单例 {@link InMemoryServiceRegistry}。
 */
@Singleton
public class DiscoveryRegistryFactory implements RegistryFactory {

    private final InMemoryServiceRegistry inMemoryRegistry;
    private final Map<String, NacosServiceRegistry> nacosRegistries = new ConcurrentHashMap<>();

    public DiscoveryRegistryFactory() {
        this(new InMemoryServiceRegistry());
    }

    @Inject
    public DiscoveryRegistryFactory(InMemoryServiceRegistry inMemoryRegistry) {
        this.inMemoryRegistry = inMemoryRegistry != null ? inMemoryRegistry : new InMemoryServiceRegistry();
    }

    @Override
    public ServiceRegistry createRegistry(RegistryConfig config) {
        if (isNacos(config)) {
            return getOrCreateNacosRegistry(config);
        }
        return inMemoryRegistry;
    }

    @Override
    public ServiceDiscovery createDiscovery(RegistryConfig config) {
        if (isNacos(config)) {
            return getOrCreateNacosRegistry(config);
        }
        return inMemoryRegistry;
    }

    @Override
    public String supportType() {
        return NacosServiceRegistry.TYPE;
    }

    public InMemoryServiceRegistry getInMemoryRegistry() {
        return inMemoryRegistry;
    }

    private NacosServiceRegistry getOrCreateNacosRegistry(RegistryConfig config) {
        String cacheKey = (config.getAddress() != null ? config.getAddress() : "127.0.0.1:8848")
                + "|" + (config.getNamespace() != null ? config.getNamespace() : "")
                + "|" + (config.getGroup() != null ? config.getGroup() : NacosServiceRegistry.DEFAULT_GROUP);
        return nacosRegistries.computeIfAbsent(cacheKey, k -> new NacosServiceRegistry(config));
    }

    private static boolean isNacos(RegistryConfig config) {
        return config != null
                && config.getType() != null
                && NacosServiceRegistry.TYPE.equalsIgnoreCase(config.getType().trim());
    }
}
