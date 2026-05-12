package com.dtc.net.cluster;

import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.net.cluster.manager.ClusterManager;
import com.dtc.net.cluster.raft.registry.RaftRegistryFactory;
import com.dtc.net.cluster.rpc.RpcClient;
import com.dtc.net.cluster.rpc.RpcProviderRegistry;
import com.dtc.net.cluster.rpc.RpcReferenceBeanPostProcessor;
import com.dtc.net.cluster.rpc.RpcServer;
import com.dtc.net.cluster.rpc.RpcServiceBeanPostProcessor;
import com.google.inject.AbstractModule;
import com.google.inject.matcher.Matchers;
import com.google.inject.spi.InjectionListener;
import com.google.inject.spi.TypeEncounter;
import com.google.inject.spi.TypeListener;

/**
 * 分布式集群的 Guice 模块；替代已删除的自研 {@code DistributedModule} / {@code ModuleProvider}。
 * <p>也可通过 {@code META-INF/services/com.google.inject.Module} 由宿主应用自动装载。</p>
 */
public class DistributedGuiceModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(RegistryFactory.class).to(RaftRegistryFactory.class).asEagerSingleton();
        bind(RpcProviderRegistry.class).asEagerSingleton();
        bind(RpcServer.class).asEagerSingleton();
        bind(RpcClient.class).asEagerSingleton();
        bind(ClusterManager.class).asEagerSingleton();

        bind(RpcServiceBeanPostProcessor.class).asEagerSingleton();
        bind(RpcReferenceBeanPostProcessor.class).asEagerSingleton();

        bindListener(Matchers.any(), new TypeListener() {
            @Override
            public <I> void hear(com.google.inject.TypeLiteral<I> type, TypeEncounter<I> encounter) {
                encounter.register((InjectionListener<I>) injectee -> {
                    encounter.getProvider(RpcReferenceBeanPostProcessor.class).get().injectRpcReferences(injectee);
                    encounter.getProvider(RpcServiceBeanPostProcessor.class).get().registerRpcService(injectee);
                });
            }
        });
    }
}
