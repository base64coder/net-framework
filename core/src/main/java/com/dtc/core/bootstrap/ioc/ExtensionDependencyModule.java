package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.spi.GatewayBinaryDispatcher;
import com.dtc.api.spi.ProtocolPipelineContributor;
import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.handler.MessageHandlerInitializer;
import com.dtc.core.network.custom.CustomCodecFactory;
import com.dtc.core.network.custom.CustomConnectionManager;
import com.dtc.core.network.custom.CustomMessageHelper;
import com.dtc.core.network.custom.CustomServer;
import com.dtc.core.network.custom.DefaultCustomCodec;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.MqttMessageHelper;
import com.dtc.core.network.mqtt.MqttServer;
import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.auth.MqttAuthenticator;
import com.dtc.core.network.mqtt.auth.MqttAuthorizer;
import com.dtc.core.network.mqtt.auth.UsernamePasswordMqttAuthenticator;
import com.dtc.core.network.mqtt.handler.MqttBrokerChannelHandler;
import com.dtc.core.network.mqtt.handler.MqttBrokerEngine;
import com.dtc.core.network.mqtt.handler.MqttConnectHandler;
import com.dtc.core.network.mqtt.handler.MqttMessageProcessor;
import com.dtc.core.network.mqtt.inflight.MqttInflightTracker;
import com.dtc.core.network.mqtt.retain.MqttRetainStore;
import com.dtc.core.network.mqtt.session.InMemoryMqttSessionStore;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.session.MqttSessionStore;
import com.dtc.core.network.mqtt.handler.MqttConnectionLifecycle;
import com.dtc.core.network.mqtt.handler.MqttKeepAliveMonitor;
import com.dtc.core.network.mqtt.handler.MqttWillService;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;
import com.dtc.core.network.tcp.DefaultTcpProtocolHandler;
import com.dtc.core.network.tcp.TcpConnectionManager;
import com.dtc.core.network.tcp.TcpMessageHelper;
import com.dtc.core.network.tcp.TcpProtocolHandler;
import com.dtc.core.network.tcp.TcpServer;
import com.dtc.core.network.udp.UdpMessageHelper;
import com.dtc.core.network.udp.UdpProtocolHandler;
import com.dtc.core.network.udp.UdpServer;
import com.dtc.core.network.websocket.WebSocketConnectionManager;
import com.dtc.core.network.websocket.WebSocketMessageHelper;
import com.dtc.core.network.websocket.WebSocketServer;
import com.dtc.core.statistics.StatisticsCollector;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.multibindings.Multibinder;
import com.google.inject.multibindings.OptionalBinder;

public class ExtensionDependencyModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(ExtensionDependencyModule.class);

    @Override
    protected void configure() {
        log.info("Configuring extension dependencies...");

        bind(StatisticsCollector.class).in(Singleton.class);

        bind(MqttServer.class).in(Singleton.class);
        bind(MqttMessageHelper.class).in(Singleton.class);
        bind(MqttConnectionManager.class).in(Singleton.class);
        bind(MqttSessionManager.class).in(Singleton.class);
        bind(MqttSessionStore.class).to(InMemoryMqttSessionStore.class).in(Singleton.class);
        bind(MqttSubscriptionManager.class).in(Singleton.class);
        bind(MqttAuthenticator.class).to(UsernamePasswordMqttAuthenticator.class).in(Singleton.class);
        bind(MqttConnectHandler.class).in(Singleton.class);
        bind(MqttMessageProcessor.class).in(Singleton.class);
        bind(MqttInflightTracker.class).in(Singleton.class);
        bind(MqttRetainStore.class).in(Singleton.class);
        bind(MqttWillService.class).in(Singleton.class);
        bind(MqttKeepAliveMonitor.class).in(Singleton.class);
        bind(MqttConnectionLifecycle.class).in(Singleton.class);
        bind(MqttBrokerEngine.class).in(Singleton.class);
        bind(MqttBrokerChannelHandler.class).in(Singleton.class);
        bind(MqttAuthorizer.class).to(AllowAllMqttAuthorizer.class).in(Singleton.class);

        bind(TcpServer.class).in(Singleton.class);
        bind(TcpMessageHelper.class).in(Singleton.class);
        bind(TcpConnectionManager.class).in(Singleton.class);
        bind(TcpProtocolHandler.class).to(DefaultTcpProtocolHandler.class).in(Singleton.class);

        OptionalBinder.newOptionalBinder(binder(), GatewayBinaryDispatcher.class);
        Multibinder.newSetBinder(binder(), ProtocolPipelineContributor.class);

        bind(WebSocketServer.class).in(Singleton.class);
        bind(WebSocketMessageHelper.class).in(Singleton.class);
        bind(WebSocketConnectionManager.class).in(Singleton.class);

        bind(CustomServer.class).in(Singleton.class);
        bind(CustomMessageHelper.class).in(Singleton.class);
        bind(CustomConnectionManager.class).in(Singleton.class);
        bind(CustomCodecFactory.class).to(DefaultCustomCodec.class).in(Singleton.class);

        bind(UdpServer.class).in(Singleton.class);
        bind(UdpMessageHelper.class).in(Singleton.class);
        bind(UdpProtocolHandler.class).in(Singleton.class);

        bind(MessageHandlerRegistry.class).in(Singleton.class);
        bind(MessageHandlerInitializer.class).in(Singleton.class);
        Multibinder.newSetBinder(binder(), StartupHook.class)
                .addBinding()
                .to(MessageHandlerInitializer.class);

        log.info("Extension dependencies configured successfully");
    }
}
