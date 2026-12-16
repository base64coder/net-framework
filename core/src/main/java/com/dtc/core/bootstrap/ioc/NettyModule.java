package com.dtc.core.bootstrap.ioc;

import com.dtc.api.spi.ProtocolPipelineContributor;
import com.dtc.core.network.netty.NettyBootstrap;
import com.dtc.core.network.netty.NettyServer;
import com.dtc.core.network.netty.NettyTransportConfig;
import com.dtc.core.network.netty.PipelineConfigurer;
import com.dtc.core.network.netty.TransportSelector;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.multibindings.Multibinder;

public class NettyModule extends AbstractModule {

    @Override
    protected void configure() {
        Multibinder.newSetBinder(binder(), ProtocolPipelineContributor.class);
        bind(NettyTransportConfig.class).in(Singleton.class);
        bind(TransportSelector.class).in(Singleton.class);
        bind(PipelineConfigurer.class).in(Singleton.class);
        bind(NettyServer.class).in(Singleton.class);
        bind(NettyBootstrap.class).in(Singleton.class);
    }
}
