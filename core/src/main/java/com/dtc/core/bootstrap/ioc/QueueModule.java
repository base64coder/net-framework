package com.dtc.core.bootstrap.ioc;

import com.dtc.core.messaging.NetworkMessageConsumer;
import com.dtc.core.messaging.NetworkMessageEventFactory;
import com.dtc.core.messaging.NetworkMessageHandler;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.messaging.handler.CustomMessageHandler;
import com.dtc.core.messaging.handler.HttpMessageHandler;
import com.dtc.core.messaging.handler.MqttMessageHandler;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.UdpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.network.http.HttpMiddlewareManager;
import com.dtc.core.network.http.HttpRequestHandler;
import com.dtc.core.network.http.HttpRouteManager;
import com.dtc.core.web.filter.FilterRegistry;
import com.dtc.core.web.interceptor.HandlerInterceptorRegistry;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class QueueModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(NetworkMessageQueue.class).in(Singleton.class);
        bind(NetworkMessageEventFactory.class).in(Singleton.class);
        bind(NetworkMessageHandler.class).in(Singleton.class);

        bind(HttpRouteManager.class).in(Singleton.class);
        bind(HttpMiddlewareManager.class).in(Singleton.class);
        bind(FilterRegistry.class).in(Singleton.class);
        bind(HandlerInterceptorRegistry.class).in(Singleton.class);
        bind(HttpRequestHandler.class).in(Singleton.class);

        bind(HttpMessageHandler.class).in(Singleton.class);
        bind(WebSocketMessageHandler.class).in(Singleton.class);
        bind(MqttMessageHandler.class).in(Singleton.class);
        bind(TcpMessageHandler.class).in(Singleton.class);
        bind(UdpMessageHandler.class).in(Singleton.class);
        bind(CustomMessageHandler.class).in(Singleton.class);

        bind(NetworkMessageConsumer.class).in(Singleton.class);
    }
}
