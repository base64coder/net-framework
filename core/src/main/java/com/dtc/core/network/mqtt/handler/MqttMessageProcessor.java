package com.dtc.core.network.mqtt.handler;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.codec.MqttDecoder;
import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.connack.Mqtt3ConnAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubComp;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;
import com.dtc.core.network.mqtt.message.suback.Mqtt5SubAck;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt3Unsubscribe;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt3UnsubAck;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt5UnsubAck;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingResp;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt3Disconnect;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.auth.Mqtt5Auth;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.auth.MqttAuthorizer;
import com.dtc.core.network.mqtt.inflight.MqttInflightTracker;
import com.dtc.core.network.mqtt.retain.MqttRetainStore;
import com.dtc.core.network.mqtt.retain.MqttRetainedMessage;
import com.dtc.core.network.mqtt.subscription.MqttSubscriptionManager;
import com.dtc.core.network.mqtt.subscription.TopicMatcher;
import com.dtc.core.network.mqtt.session.MqttSession;
import com.dtc.core.network.mqtt.session.MqttSessionManager;
import com.dtc.core.network.mqtt.session.MqttConnectionState;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MQTT 消息处理器
 * 
 * 统一处理所有 MQTT 消息类型
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Singleton
public class MqttMessageProcessor {
    
    private static final Logger log = LoggerFactory.getLogger(MqttMessageProcessor.class);
    
    private final MqttConnectionManager connectionManager;
    private final MqttSessionManager sessionManager;
    private final MqttSubscriptionManager subscriptionManager;
    private final MqttConnectHandler connectHandler;
    private final MqttAuthorizer authorizer;
    private final MqttInflightTracker inflightTracker;
    private final MqttRetainStore retainStore;
    
    private final AtomicInteger packetIdGenerator = new AtomicInteger(1);
    
    @Inject
    public MqttMessageProcessor(@NotNull MqttConnectionManager connectionManager,
                                @NotNull MqttSessionManager sessionManager,
                                @NotNull MqttSubscriptionManager subscriptionManager,
                                @NotNull MqttConnectHandler connectHandler,
                                @NotNull MqttAuthorizer authorizer,
                                @NotNull MqttInflightTracker inflightTracker,
                                @NotNull MqttRetainStore retainStore) {
        this.connectionManager = connectionManager;
        this.sessionManager = sessionManager;
        this.subscriptionManager = subscriptionManager;
        this.connectHandler = connectHandler;
        this.authorizer = authorizer;
        this.inflightTracker = inflightTracker;
        this.retainStore = retainStore;
    }
    
    /**
     * 处理 MQTT 消息
     * 
     * @param ctx 通道上下文
     * @param buffer 消息缓冲区
     * @return 响应消息（如果有）
     */
    @Nullable
    public MqttMessage processMessage(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf buffer) {
        // 使用统一解码器，自动检测协议版本
        MqttMessage message = MqttDecoder.decode(buffer);
        if (message == null) {
            log.warn("Failed to decode MQTT message");
            return null;
        }
        
        MqttMessageType messageType = message.getMessageType();
        
        try {
            switch (messageType) {
                case CONNECT:
                    if (message instanceof com.dtc.core.network.mqtt.message.connect.Mqtt5Connect) {
                        return handleConnect(ctx, (com.dtc.core.network.mqtt.message.connect.Mqtt5Connect) message);
                    } else {
                        return handleConnect(ctx, (Mqtt3Connect) message);
                    }
                case PUBLISH:
                    if (message instanceof com.dtc.core.network.mqtt.message.publish.Mqtt5Publish) {
                        return handlePublish(ctx, (com.dtc.core.network.mqtt.message.publish.Mqtt5Publish) message);
                    } else {
                        return handlePublish(ctx, (Mqtt3Publish) message);
                    }
                case PUBACK:
                    if (message instanceof com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck) {
                        handlePubAck(ctx, (com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck) message);
                    } else {
                        handlePubAck(ctx, (Mqtt3PubAck) message);
                    }
                    return null;
                case PUBREC:
                    if (message instanceof com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec) {
                        return handlePubRec(ctx, (com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec) message);
                    } else {
                        return handlePubRec(ctx, (Mqtt3PubRec) message);
                    }
                case PUBREL:
                    if (message instanceof com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel) {
                        return handlePubRel(ctx, (com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel) message);
                    } else {
                        return handlePubRel(ctx, (Mqtt3PubRel) message);
                    }
                case PUBCOMP:
                    if (message instanceof com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp) {
                        handlePubComp(ctx, (com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp) message);
                    } else {
                        handlePubComp(ctx, (Mqtt3PubComp) message);
                    }
                    return null;
                case SUBSCRIBE:
                    if (message instanceof Mqtt5Subscribe) {
                        return handleSubscribe(ctx, (Mqtt5Subscribe) message);
                    } else {
                        return handleSubscribe(ctx, (Mqtt3Subscribe) message);
                    }
                case UNSUBSCRIBE:
                    if (message instanceof com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe) {
                        return handleUnsubscribe(ctx, (com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe) message);
                    } else {
                        return handleUnsubscribe(ctx, (Mqtt3Unsubscribe) message);
                    }
                case PINGREQ:
                    return handlePingReq(ctx, (Mqtt3PingReq) message);
                case DISCONNECT:
                    if (message instanceof Mqtt5Disconnect) {
                        handleDisconnect(ctx, (Mqtt5Disconnect) message);
                    } else {
                        handleDisconnect(ctx, (Mqtt3Disconnect) message);
                    }
                    return null;
                case AUTH:
                    handleAuth(ctx, (Mqtt5Auth) message);
                    return null;
                default:
                    log.warn("Unhandled MQTT message type: {}", messageType);
                    return null;
            }
        } catch (Exception e) {
            log.error("Error processing MQTT message: {}", messageType, e);
            return null;
        }
    }
    
    /**
     * 处理 CONNECT 消息 (MQTT 3.1/3.1.1)
     */
    @NotNull
    private Mqtt3ConnAck handleConnect(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Connect connect) {
        return connectHandler.handleConnect(ctx, connect);
    }
    
    /**
     * 处理 CONNECT 消息 (MQTT 5.0)
     */
    @NotNull
    private com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck handleConnect(
            @NotNull ChannelHandlerContext ctx, 
            @NotNull com.dtc.core.network.mqtt.message.connect.Mqtt5Connect connect) {
        // TODO: 实现 MQTT 5.0 CONNECT 处理
        log.info("Processing MQTT 5.0 CONNECT from client: {}", connect.getClientIdentifier());
        
        // 简化实现：返回成功响应
        Mqtt5Properties properties = new Mqtt5Properties();
        return new com.dtc.core.network.mqtt.message.connack.Mqtt5ConnAck(
            false, Mqtt5ReasonCode.SUCCESS, properties);
    }
    
    /**
     * 处理 PUBLISH 消息 (MQTT 3.1/3.1.1)
     */
    @Nullable
    private MqttMessage handlePublish(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Publish publish) {
        String topic = publish.getTopic();
        MqttQoS qos = publish.getQos();

        if (!TopicMatcher.isValidTopicName(topic)) {
            log.warn("Invalid publish topic: {}", topic);
            return null;
        }

        String publisherId = getClientId(ctx);
        if (publisherId != null && !authorizer.authorizePublish(publisherId, topic)) {
            log.warn("ACL denied publish client={} topic={}", publisherId, topic);
            return null;
        }

        log.debug("Processing PUBLISH: topic={}, qos={}, packetId={}",
                topic, qos, publish.getPacketIdentifier());

        retainStore.store(publish);
        routePublishToSubscribers(publish, publisherId);

        if (qos == MqttQoS.AT_MOST_ONCE) {
            return null;
        }
        if (qos == MqttQoS.AT_LEAST_ONCE) {
            return new Mqtt3PubAck(publish.getPacketIdentifier());
        }
        if (qos == MqttQoS.EXACTLY_ONCE) {
            return new Mqtt3PubRec(publish.getPacketIdentifier());
        }
        return null;
    }

    private void routePublishToSubscribers(@NotNull Mqtt3Publish publish, @Nullable String publisherId) {
        var subscriptions = subscriptionManager.findSubscriptions(publish.getTopic());
        for (var subscription : subscriptions) {
            String clientId = subscription.getClientId();
            if (publisherId != null && publisherId.equals(clientId)) {
                continue;
            }
            ChannelHandlerContext clientCtx = connectionManager.getConnection(clientId);
            if (clientCtx == null || !clientCtx.channel().isActive()) {
                continue;
            }
            MqttQoS grantedQos = MqttQoS.min(subscription.getRequestedQos(), publish.getQos());
            deliverToSubscriber(
                    clientId,
                    clientCtx,
                    publish.getTopic(),
                    publish.getPayload(),
                    grantedQos,
                    publish.isRetain());
        }
    }

    private void deliverToSubscriber(
            @NotNull String clientId,
            @NotNull ChannelHandlerContext clientCtx,
            @NotNull String topic,
            @NotNull byte[] payload,
            @NotNull MqttQoS grantedQos,
            boolean retain) {
        if (grantedQos == MqttQoS.AT_MOST_ONCE) {
            Mqtt3Publish routed = new Mqtt3Publish(topic, payload, MqttQoS.AT_MOST_ONCE, retain, false, 0);
            clientCtx.writeAndFlush(Unpooled.wrappedBuffer(routed.encode()));
            return;
        }
        int outboundPacketId = generatePacketId();
        if (grantedQos == MqttQoS.AT_LEAST_ONCE) {
            inflightTracker.trackOutboundQoS1(clientId, outboundPacketId);
            Mqtt3Publish routed = new Mqtt3Publish(
                    topic, payload, MqttQoS.AT_LEAST_ONCE, retain, false, outboundPacketId);
            clientCtx.writeAndFlush(Unpooled.wrappedBuffer(routed.encode()));
            return;
        }
        inflightTracker.trackOutboundQoS2(clientId, outboundPacketId);
        Mqtt3Publish routed = new Mqtt3Publish(
                topic, payload, MqttQoS.EXACTLY_ONCE, retain, false, outboundPacketId);
        clientCtx.writeAndFlush(Unpooled.wrappedBuffer(routed.encode()));
    }

    private void deliverRetainedForFilter(
            @NotNull String clientId, @NotNull String topicFilter, @NotNull MqttQoS requestedQos) {
        ChannelHandlerContext clientCtx = connectionManager.getConnection(clientId);
        if (clientCtx == null || !clientCtx.channel().isActive()) {
            return;
        }
        for (MqttRetainedMessage retained : retainStore.findMatching(topicFilter)) {
            MqttQoS grantedQos = MqttQoS.min(requestedQos, retained.qos());
            deliverToSubscriber(clientId, clientCtx, retained.topic(), retained.payload(), grantedQos, true);
        }
    }
    
    /**
     * 处理 PUBLISH 消息 (MQTT 5.0)
     */
    @Nullable
    private MqttMessage handlePublish(@NotNull ChannelHandlerContext ctx, @NotNull com.dtc.core.network.mqtt.message.publish.Mqtt5Publish publish) {
        String topic = publish.getTopic();
        MqttQoS qos = publish.getQos();
        
        log.debug("Processing MQTT 5.0 PUBLISH: topic={}, qos={}, packetId={}", 
            topic, qos, publish.getPacketIdentifier());
        
        // 查找订阅者
        var subscriptions = subscriptionManager.findSubscriptions(topic);
        
        // 路由消息到订阅者
        for (var subscription : subscriptions) {
            String clientId = subscription.getClientId();
            ChannelHandlerContext clientCtx = connectionManager.getConnection(clientId);
            
            if (clientCtx != null && clientCtx.channel().isActive()) {
                MqttQoS grantedQos = MqttQoS.min(subscription.getRequestedQos(), qos);
                
                // 创建新的 PUBLISH 消息
                com.dtc.core.network.mqtt.message.publish.Mqtt5Publish routedPublish = 
                    new com.dtc.core.network.mqtt.message.publish.Mqtt5Publish(
                        topic,
                        publish.getPayload(),
                        grantedQos,
                        publish.isRetain(),
                        false,
                        grantedQos.getValue() > 0 ? generatePacketId() : 0,
                        publish.getProperties() // 保留原始属性
                    );
                
                clientCtx.writeAndFlush(io.netty.buffer.Unpooled.wrappedBuffer(routedPublish.encode()));
            }
        }
        
        // 根据 QoS 返回确认消息
        Mqtt5Properties properties = new Mqtt5Properties();
        if (qos == MqttQoS.AT_LEAST_ONCE) {
            return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck(
                publish.getPacketIdentifier(), Mqtt5ReasonCode.SUCCESS, properties);
        } else if (qos == MqttQoS.EXACTLY_ONCE) {
            // TODO: 实现 PUBREC
            return null;
        }
        
        return null; // QoS 0 不需要确认
    }
    
    /**
     * 处理 PUBACK 消息 (MQTT 3.1/3.1.1)
     */
    private void handlePubAck(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3PubAck pubAck) {
        String clientId = getClientId(ctx);
        if (clientId != null) {
            inflightTracker.completePubAck(clientId, pubAck.getPacketIdentifier());
        }
        log.debug("Received PUBACK: client={}, packetId={}", clientId, pubAck.getPacketIdentifier());
    }
    
    /**
     * 处理 PUBACK 消息 (MQTT 5.0)
     */
    private void handlePubAck(@NotNull ChannelHandlerContext ctx, @NotNull com.dtc.core.network.mqtt.message.publish.Mqtt5PubAck pubAck) {
        log.debug("Received MQTT 5.0 PUBACK: packetId={}, reasonCode={}", 
            pubAck.getPacketIdentifier(), pubAck.getReasonCode());
        // TODO: 从会话中移除未确认的 QoS 1 消息
    }
    
    /**
     * 处理 PUBREC 消息 (MQTT 3.1/3.1.1)
     */
    @NotNull
    private Mqtt3PubRel handlePubRec(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3PubRec pubRec) {
        String clientId = getClientId(ctx);
        if (clientId != null) {
            inflightTracker.advanceToPubComp(clientId, pubRec.getPacketIdentifier());
        }
        log.debug("Received PUBREC: client={}, packetId={}", clientId, pubRec.getPacketIdentifier());
        return new Mqtt3PubRel(pubRec.getPacketIdentifier());
    }
    
    /**
     * 处理 PUBREC 消息 (MQTT 5.0)
     */
    @NotNull
    private com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel handlePubRec(
            @NotNull ChannelHandlerContext ctx, 
            @NotNull com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec pubRec) {
        log.debug("Received MQTT 5.0 PUBREC: packetId={}, reasonCode={}", 
            pubRec.getPacketIdentifier(), pubRec.getReasonCode());
        Mqtt5Properties properties = new Mqtt5Properties();
        return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel(
            pubRec.getPacketIdentifier(), Mqtt5ReasonCode.SUCCESS, properties);
    }
    
    /**
     * 处理 PUBREL 消息 (MQTT 3.1/3.1.1)
     */
    @NotNull
    private Mqtt3PubComp handlePubRel(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3PubRel pubRel) {
        log.debug("Received PUBREL: packetId={}", pubRel.getPacketIdentifier());
        return new Mqtt3PubComp(pubRel.getPacketIdentifier());
    }
    
    /**
     * 处理 PUBREL 消息 (MQTT 5.0)
     */
    @NotNull
    private com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp handlePubRel(
            @NotNull ChannelHandlerContext ctx, 
            @NotNull com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel pubRel) {
        log.debug("Received MQTT 5.0 PUBREL: packetId={}, reasonCode={}", 
            pubRel.getPacketIdentifier(), pubRel.getReasonCode());
        Mqtt5Properties properties = new Mqtt5Properties();
        return new com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp(
            pubRel.getPacketIdentifier(), Mqtt5ReasonCode.SUCCESS, properties);
    }
    
    /**
     * 处理 PUBCOMP 消息 (MQTT 3.1/3.1.1)
     */
    private void handlePubComp(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3PubComp pubComp) {
        String clientId = getClientId(ctx);
        if (clientId != null) {
            inflightTracker.completePubComp(clientId, pubComp.getPacketIdentifier());
        }
        log.debug("Received PUBCOMP: client={}, packetId={}", clientId, pubComp.getPacketIdentifier());
    }
    
    /**
     * 处理 PUBCOMP 消息 (MQTT 5.0)
     */
    private void handlePubComp(@NotNull ChannelHandlerContext ctx, 
                               @NotNull com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp pubComp) {
        log.debug("Received MQTT 5.0 PUBCOMP: packetId={}, reasonCode={}", 
            pubComp.getPacketIdentifier(), pubComp.getReasonCode());
        // TODO: 从会话中移除未确认的 QoS 2 消息
    }
    
    /**
     * 处理 SUBSCRIBE 消息 (MQTT 3.1/3.1.1)
     */
    @NotNull
    private Mqtt3SubAck handleSubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Subscribe subscribe) {
        String clientId = getClientId(ctx);
        if (clientId == null) {
            log.warn("Cannot subscribe: client not connected");
            return new Mqtt3SubAck(subscribe.getPacketIdentifier(), new ArrayList<>());
        }
        
        List<MqttQoS> grantedQosLevels = new ArrayList<>();
        
        for (var subscriptionRequest : subscribe.getSubscriptions()) {
            String topicFilter = subscriptionRequest.getTopicFilter();
            MqttQoS requestedQos = subscriptionRequest.getRequestedQos();
            
            // 添加订阅
            MqttQoS grantedQos = subscriptionManager.subscribe(clientId, topicFilter, requestedQos);
            grantedQosLevels.add(grantedQos);
            
            log.info("Client {} subscribed to {} with QoS {}", clientId, topicFilter, grantedQos);
        }
        
        return new Mqtt3SubAck(subscribe.getPacketIdentifier(), grantedQosLevels);
    }

    /**
     * SUBACK 发出后投递匹配的 Retain 消息（MQTT 常见顺序）。
     */
    public void deliverRetainedAfterSubAck(
            @NotNull ChannelHandlerContext ctx,
            @NotNull Mqtt3Subscribe subscribe,
            @NotNull List<MqttQoS> grantedQosLevels) {
        String clientId = getClientId(ctx);
        if (clientId == null) {
            return;
        }
        var requests = subscribe.getSubscriptions();
        for (int i = 0; i < requests.size() && i < grantedQosLevels.size(); i++) {
            MqttQoS granted = grantedQosLevels.get(i);
            if (granted != MqttQoS.FAILURE) {
                deliverRetainedForFilter(clientId, requests.get(i).getTopicFilter(), granted);
            }
        }
    }
    
    /**
     * 处理 SUBSCRIBE 消息 (MQTT 5.0)
     */
    @NotNull
    private Mqtt5SubAck handleSubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt5Subscribe subscribe) {
        String clientId = getClientId(ctx);
        if (clientId == null) {
            log.warn("Cannot subscribe: client not connected");
            Mqtt5Properties properties = new Mqtt5Properties();
            return new Mqtt5SubAck(subscribe.getPacketIdentifier(), 
                java.util.Collections.singletonList(Mqtt5ReasonCode.UNSPECIFIED_ERROR), properties);
        }
        
        List<Mqtt5ReasonCode> reasonCodes = new ArrayList<>();
        
        for (var subscriptionRequest : subscribe.getSubscriptions()) {
            String topicFilter = subscriptionRequest.getTopicFilter();
            MqttQoS requestedQos = subscriptionRequest.getRequestedQos();
            
            // 添加订阅
            MqttQoS grantedQos = subscriptionManager.subscribe(clientId, topicFilter, requestedQos);
            
            // 转换为原因码
            Mqtt5ReasonCode reasonCode;
            switch (grantedQos) {
                case AT_MOST_ONCE:
                    reasonCode = Mqtt5ReasonCode.GRANTED_QOS_0;
                    break;
                case AT_LEAST_ONCE:
                    reasonCode = Mqtt5ReasonCode.GRANTED_QOS_1;
                    break;
                case EXACTLY_ONCE:
                    reasonCode = Mqtt5ReasonCode.GRANTED_QOS_2;
                    break;
                default:
                    reasonCode = Mqtt5ReasonCode.UNSPECIFIED_ERROR;
            }
            reasonCodes.add(reasonCode);
            
            log.info("Client {} subscribed to {} with QoS {}", clientId, topicFilter, grantedQos);
        }
        
        return new Mqtt5SubAck(subscribe.getPacketIdentifier(), reasonCodes, subscribe.getProperties());
    }
    
    /**
     * 处理 UNSUBSCRIBE 消息 (MQTT 3.1/3.1.1)
     */
    @NotNull
    private Mqtt3UnsubAck handleUnsubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Unsubscribe unsubscribe) {
        String clientId = getClientId(ctx);
        if (clientId == null) {
            log.warn("Cannot unsubscribe: client not connected");
            return new Mqtt3UnsubAck(unsubscribe.getPacketIdentifier());
        }
        
        for (String topicFilter : unsubscribe.getTopicFilters()) {
            subscriptionManager.unsubscribe(clientId, topicFilter);
            log.info("Client {} unsubscribed from {}", clientId, topicFilter);
        }
        
        return new Mqtt3UnsubAck(unsubscribe.getPacketIdentifier());
    }
    
    /**
     * 处理 UNSUBSCRIBE 消息 (MQTT 5.0)
     */
    @NotNull
    private Mqtt5UnsubAck handleUnsubscribe(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt5Unsubscribe unsubscribe) {
        String clientId = getClientId(ctx);
        if (clientId == null) {
            log.warn("Cannot unsubscribe: client not connected");
            Mqtt5Properties properties = new Mqtt5Properties();
            return new Mqtt5UnsubAck(unsubscribe.getPacketIdentifier(), 
                java.util.Collections.singletonList(Mqtt5ReasonCode.UNSPECIFIED_ERROR), properties);
        }
        
        List<Mqtt5ReasonCode> reasonCodes = new ArrayList<>();
        
        for (String topicFilter : unsubscribe.getTopicFilters()) {
            boolean removed = subscriptionManager.unsubscribe(clientId, topicFilter);
            if (removed) {
                reasonCodes.add(Mqtt5ReasonCode.SUCCESS);
                log.info("Client {} unsubscribed from {}", clientId, topicFilter);
            } else {
                reasonCodes.add(Mqtt5ReasonCode.NO_SUBSCRIPTION_EXISTED);
                log.warn("Client {} tried to unsubscribe from non-existent subscription: {}", 
                    clientId, topicFilter);
            }
        }
        
        return new Mqtt5UnsubAck(unsubscribe.getPacketIdentifier(), reasonCodes, unsubscribe.getProperties());
    }
    
    /**
     * 处理 PINGREQ 消息
     */
    @NotNull
    private Mqtt3PingResp handlePingReq(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3PingReq pingReq) {
        log.debug("Received PINGREQ from client: {}", ctx.channel().remoteAddress());
        return new Mqtt3PingResp();
    }
    
    /**
     * 处理 DISCONNECT 消息 (MQTT 3.1/3.1.1)
     */
    private void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt3Disconnect disconnect) {
        String clientId = getClientId(ctx);
        if (clientId != null) {
            log.info("Client {} disconnected", clientId);
            subscriptionManager.unsubscribeAll(clientId);
            inflightTracker.removeClient(clientId);
            connectionManager.removeConnection(clientId);
            MqttConnectionState.clear(ctx.channel());
        }
    }
    
    /**
     * 处理 DISCONNECT 消息 (MQTT 5.0)
     */
    private void handleDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt5Disconnect disconnect) {
        String clientId = getClientId(ctx);
        if (clientId != null) {
            log.info("Client {} disconnected: reasonCode={}, reasonString={}", 
                clientId, disconnect.getReasonCode(), 
                disconnect.getProperties().getReasonString());
            subscriptionManager.unsubscribeAll(clientId);
            inflightTracker.removeClient(clientId);
            connectionManager.removeConnection(clientId);
            MqttConnectionState.clear(ctx.channel());
        }
    }
    
    /**
     * 处理 AUTH 消息 (MQTT 5.0)
     */
    private void handleAuth(@NotNull ChannelHandlerContext ctx, @NotNull Mqtt5Auth auth) {
        log.debug("Received AUTH message: reasonCode={}", auth.getReasonCode());
        // TODO: 实现增强认证逻辑
    }
    
    /**
     * 获取客户端ID（简化实现）
     */
    @Nullable
    private String getClientId(@NotNull ChannelHandlerContext ctx) {
        String fromChannel = MqttConnectionState.clientId(ctx);
        if (fromChannel != null) {
            return fromChannel;
        }
        for (String clientId : connectionManager.getActiveClientIds()) {
            if (connectionManager.getConnection(clientId) == ctx) {
                return clientId;
            }
        }
        return null;
    }
    
    /**
     * 生成包标识符
     */
    private int generatePacketId() {
        int id = packetIdGenerator.getAndIncrement();
        if (id > 65535) {
            packetIdGenerator.set(1);
            return 1;
        }
        return id;
    }
}
