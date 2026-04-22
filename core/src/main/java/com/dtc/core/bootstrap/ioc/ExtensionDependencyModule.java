package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.handler.MessageHandlerInitializer;
import com.dtc.core.network.custom.CustomCodecFactory;
import com.dtc.core.network.custom.CustomConnectionManager;
import com.dtc.core.network.custom.CustomMessageHelper;
import com.dtc.core.network.custom.CustomServer;
import com.dtc.core.network.custom.DefaultCustomCodec;
import com.dtc.core.network.http.HttpResponseHandler;
import com.dtc.core.network.http.HttpServer;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.MqttMessageHelper;
import com.dtc.core.network.mqtt.MqttServer;
import com.dtc.core.network.tcp.GrpcTcpProtocolHandler;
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
import com.dtc.core.web.argument.HandlerMethodArgumentResolverComposite;
import com.dtc.core.web.argument.PathVariableMethodArgumentResolver;
import com.dtc.core.web.argument.RequestBodyMethodArgumentResolver;
import com.dtc.core.web.argument.RequestParamMethodArgumentResolver;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class ExtensionDependencyModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(ExtensionDependencyModule.class);

    @Override
    protected void configure() {
        log.info("Configuring extension dependencies...");

        bind(StatisticsCollector.class).in(Singleton.class);

        bind(MqttServer.class).in(Singleton.class);
        bind(MqttMessageHelper.class).in(Singleton.class);
        bind(MqttConnectionManager.class).in(Singleton.class);

        bind(TcpServer.class).in(Singleton.class);
        bind(TcpMessageHelper.class).in(Singleton.class);
        bind(TcpConnectionManager.class).in(Singleton.class);
        bind(TcpProtocolHandler.class).to(GrpcTcpProtocolHandler.class).in(Singleton.class);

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

        bind(HttpServer.class).in(Singleton.class);
        bind(HttpResponseHandler.class).in(Singleton.class);

        bind(HandlerMethodArgumentResolverComposite.class).in(Singleton.class);
        bind(PathVariableMethodArgumentResolver.class).in(Singleton.class);
        bind(RequestParamMethodArgumentResolver.class).in(Singleton.class);
        bind(RequestBodyMethodArgumentResolver.class).in(Singleton.class);

        bind(MessageHandlerRegistry.class).in(Singleton.class);
        // 懒加载时没有任何组件依赖 Initializer，@PostConstruct 不会触发；必须急切实例化以完成 scanAndRegister
        bind(MessageHandlerInitializer.class).asEagerSingleton();

        log.info("Extension dependencies configured successfully");
    }
}
