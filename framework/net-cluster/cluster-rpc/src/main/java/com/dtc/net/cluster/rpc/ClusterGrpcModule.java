package com.dtc.net.cluster.rpc;

import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.cluster.registry.RegistryConfig;
import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.core.cluster.registry.ServiceDiscovery;
import com.dtc.core.cluster.registry.ServiceRegistry;
import com.dtc.net.cluster.discovery.DiscoveryRegistryFactory;
import com.dtc.net.cluster.discovery.InMemoryServiceRegistry;
import com.dtc.net.cluster.loadbalance.LoadBalancer;
import com.dtc.net.cluster.loadbalance.WeightedRoundRobinLoadBalancer;
import com.dtc.net.cluster.rpc.grpc.GrpcRpcClient;
import com.dtc.net.cluster.rpc.grpc.GrpcRpcServer;
import com.dtc.net.cluster.rpc.stream.GatewayStreamTransport;
import com.dtc.net.cluster.rpc.stream.GrpcGatewayControlServer;
import com.dtc.net.cluster.rpc.stream.GrpcGatewayStreamClient;
import com.google.inject.AbstractModule;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provides;
import com.google.inject.Scopes;
import jakarta.inject.Singleton;

/**
 * 集群 gRPC 传输与服务发现 Guice 模块
 * 替代已下线的 {@code cluster-raft} {@code DistributedGuiceModule}。
 */
public class ClusterGrpcModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(InMemoryServiceRegistry.class).in(Scopes.SINGLETON);
        bind(DiscoveryRegistryFactory.class).in(Scopes.SINGLETON);
        bind(RegistryFactory.class).to(DiscoveryRegistryFactory.class);
        bind(GrpcGatewayStreamClient.class).in(Scopes.SINGLETON);
        bind(GatewayStreamTransport.class).to(GrpcGatewayStreamClient.class);
        bind(GrpcGatewayControlServer.class).in(Scopes.SINGLETON);
        bind(LoadBalancer.class).to(WeightedRoundRobinLoadBalancer.class).in(Scopes.SINGLETON);
        bind(RpcProviderRegistry.class).in(Scopes.SINGLETON);
        bind(GrpcRpcClient.class).in(Scopes.SINGLETON);
        bind(GrpcRpcServer.class).in(Scopes.SINGLETON);
    }

    @Provides
    @Singleton
    RegistryConfig provideRegistryConfig(Injector injector) {
        RegistryConfig config = new RegistryConfig();
        if (injector.getExistingBinding(Key.get(ConfigurationService.class)) != null) {
            ConfigurationService cs = injector.getInstance(ConfigurationService.class);
            config.setType(cs.getConfiguration("dtc.registry.type", "memory"));
            config.setAddress(cs.getConfiguration("dtc.registry.address", "127.0.0.1:8848"));
            config.setNamespace(cs.getConfiguration("dtc.registry.namespace", ""));
            config.setGroup(cs.getConfiguration("dtc.registry.group", "DEFAULT_GROUP"));
        } else {
            config.setType("memory");
        }
        return config;
    }

    @Provides
    @Singleton
    ServiceRegistry provideServiceRegistry(RegistryFactory factory, RegistryConfig config) {
        return factory.createRegistry(config);
    }

    @Provides
    @Singleton
    ServiceDiscovery provideServiceDiscovery(RegistryFactory factory, RegistryConfig config) {
        return factory.createDiscovery(config);
    }
}
