package com.dtc.core.bootstrap.ioc;

import com.dtc.core.network.netty.NettyBootstrap;
import com.dtc.core.network.netty.NettyServer;
import com.dtc.core.network.netty.PipelineConfigurer;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * Netty 服务器模块
 * 配置 Netty 相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class NettyModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定 PipelineConfigurer（NettyServer 依赖它，必须在 NettyServer 之前绑定）
        bind(PipelineConfigurer.class).asEagerSingleton();
        
        // 绑定 Netty 服务器实例
        bind(NettyServer.class).asEagerSingleton();

        // 绑定 Netty 启动器
        bind(NettyBootstrap.class).asEagerSingleton();
    }
}
