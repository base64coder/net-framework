package com.dtc.net.cluster;

import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.core.cluster.registry.RegistryFactory;
import com.dtc.net.cluster.manager.ClusterManager;
import com.dtc.net.cluster.raft.registry.RaftRegistryFactory;
import com.dtc.net.cluster.rpc.RpcProviderRegistry;
import com.dtc.net.cluster.rpc.RpcServiceBeanPostProcessor;
import com.dtc.framework.beans.factory.BeanPostProcessor;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.module.multibindings.Multibinder;

/**
 * 分布式集群模块
 * 配置集群相关的依赖注入
 */
public class DistributedModule extends AbstractModule {
    
    @Override
    protected void configure() {
        // 绑定注册中心工厂
        bind(RegistryFactory.class).to(RaftRegistryFactory.class).asEagerSingleton();
        
        // 绑定 RPC 相关组件
        bind(RpcProviderRegistry.class).asEagerSingleton();
        bind(com.dtc.net.cluster.rpc.RpcServer.class).asEagerSingleton();
        bind(com.dtc.net.cluster.rpc.RpcClient.class).asEagerSingleton();
        
        // 绑定集群管理器
        bind(ClusterManager.class).asEagerSingleton();
        
        // 注册 BeanPostProcessor（直接绑定，框架会自动收集到 Set<BeanPostProcessor>）
        bind(RpcServiceBeanPostProcessor.class).asEagerSingleton();
        bind(com.dtc.net.cluster.rpc.RpcReferenceBeanPostProcessor.class).asEagerSingleton();
        
        // 注册 StartupHook（直接绑定，框架会自动收集到 Set<StartupHook>）
        // ClusterManager 已经绑定为单例，会自动注入到 Set<StartupHook>
    }
}
