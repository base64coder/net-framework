package com.dtc.core.bootstrap.ioc;

import com.dtc.core.network.netty.NettyBootstrap;
import com.dtc.core.network.netty.NettyServer;
import com.dtc.core.network.netty.PipelineConfigurer;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class NettyModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(PipelineConfigurer.class).in(Singleton.class);
        bind(NettyServer.class).in(Singleton.class);
        bind(NettyBootstrap.class).in(Singleton.class);
    }
}
