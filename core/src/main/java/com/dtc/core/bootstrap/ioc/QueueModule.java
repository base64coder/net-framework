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
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 队列模块
 * 配置队列相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class QueueModule extends AbstractModule {

    @Override
    protected void configure() {
        // 先绑定队列（NetworkMessageHandler 依赖它）
        bind(NetworkMessageQueue.class).asEagerSingleton();
        
        // 绑定网络消息事件工厂
        bind(NetworkMessageEventFactory.class).asEagerSingleton();
        
        // 绑定网络消息处理器（依赖 NetworkMessageQueue 和 ProtobufSerializer）
        bind(NetworkMessageHandler.class).asEagerSingleton();
        
        // 绑定 HTTP 相关组件（HttpMessageHandler 依赖它们）
        bind(HttpRouteManager.class).asEagerSingleton();
        bind(HttpMiddlewareManager.class).asEagerSingleton();
        bind(FilterRegistry.class).asEagerSingleton();
        bind(HandlerInterceptorRegistry.class).asEagerSingleton();
        bind(HttpRequestHandler.class).asEagerSingleton();
        
        // 绑定所有协议消息处理器（NetworkMessageConsumer 依赖它们）
        bind(HttpMessageHandler.class).asEagerSingleton();
        bind(WebSocketMessageHandler.class).asEagerSingleton();
        bind(MqttMessageHandler.class).asEagerSingleton();
        bind(TcpMessageHandler.class).asEagerSingleton();
        bind(UdpMessageHandler.class).asEagerSingleton();
        bind(CustomMessageHandler.class).asEagerSingleton();
        
        // 绑定网络消息消费者（依赖所有消息处理器）
        bind(NetworkMessageConsumer.class).asEagerSingleton();
    }
}
