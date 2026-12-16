package com.dtc.core.network.netty;

import java.util.Locale;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.spi.ProtocolPipelineContributor;
import com.dtc.core.network.mqtt.codec.MqttFrameDecoder;
import com.dtc.core.network.mqtt.handler.MqttBrokerChannelHandler;
import com.dtc.core.network.netty.codec.CodecFactory;
import com.dtc.core.network.netty.stomp.StompOverWebSocketBrokerHandler;

import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Netty Pipeline 配置器。
 * <p>支持通过 {@link ProtocolPipelineContributor}（{@link ServiceLoader} + 可选 Guice Multibinder）
 * 动态注册或覆盖协议管线，同时内置 {@code websocket / mqtt / tcp / customprotocol} 默认兜底。
 */
@Singleton
public class PipelineConfigurer {

    private static final Logger log = LoggerFactory.getLogger(PipelineConfigurer.class);
    private static final int MAX_FRAME_LENGTH = 1024 * 1024; // 1MB

    private final CodecFactory codecFactory;
    private final MqttBrokerChannelHandler mqttBrokerChannelHandler;
    private final Map<String, BiConsumer<ChannelPipeline, ProtocolExtension>> pipelineConfigurers =
            new ConcurrentHashMap<>();

    @Inject
    public PipelineConfigurer(@NotNull CodecFactory codecFactory,
            @NotNull MqttBrokerChannelHandler mqttBrokerChannelHandler) {
        this.codecFactory = codecFactory;
        this.mqttBrokerChannelHandler = mqttBrokerChannelHandler;
        initializeBuiltinPipelineConfigurers();
        loadSpiContributors();
    }

    /**
     * 可选注入来自 Guice Multibinder 的 {@link ProtocolPipelineContributor} 集合。
     */
    @com.google.inject.Inject(optional = true)
    public void setContributors(@NotNull Set<ProtocolPipelineContributor> contributors) {
        for (ProtocolPipelineContributor contributor : contributors) {
            registerContributor(contributor);
        }
    }

    /**
     * 动态注册或覆盖指定协议的管线装配器。
     */
    public void registerContributor(@NotNull ProtocolPipelineContributor contributor) {
        String name = contributor.protocolName();
        if (name == null || name.isBlank()) {
            log.warn("Ignoring ProtocolPipelineContributor with blank protocolName: {}",
                    contributor.getClass().getName());
            return;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        pipelineConfigurers.put(key, contributor::configurePipeline);
        log.info("Registered ProtocolPipelineContributor for '{}': {}",
                key, contributor.getClass().getName());
    }

    private void initializeBuiltinPipelineConfigurers() {
        pipelineConfigurers.put("websocket", this::configureWebSocketPipeline);
        pipelineConfigurers.put("ws", this::configureWebSocketPipeline);
        pipelineConfigurers.put("wss", this::configureWebSocketPipeline);
        pipelineConfigurers.put("mqtt", this::configureMqttPipeline);
        pipelineConfigurers.put("tcp", this::configureTcpPipeline);
        pipelineConfigurers.put("customprotocol", this::configureCustomPipeline);
        pipelineConfigurers.put("custom", this::configureCustomPipeline);
    }

    private void loadSpiContributors() {
        try {
            ServiceLoader<ProtocolPipelineContributor> loader =
                    ServiceLoader.load(ProtocolPipelineContributor.class);
            for (ProtocolPipelineContributor contributor : loader) {
                registerContributor(contributor);
            }
        } catch (ServiceConfigurationError | Exception e) {
            log.warn("Failed to load ProtocolPipelineContributor via ServiceLoader, continuing with built-ins", e);
        }
    }

    /**
     * 根据扩展的协议名称配置 Channel Pipeline。
     */
    public void configurePipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension) {
        if (extension == null) {
            configureDefaultPipeline(pipeline, null);
            return;
        }

        String protocolName = extension.getProtocolName().toLowerCase(Locale.ROOT);
        BiConsumer<ChannelPipeline, ProtocolExtension> configurer = pipelineConfigurers.get(protocolName);

        if (configurer != null) {
            configurer.accept(pipeline, extension);
            log.debug("已配置 {} pipeline，扩展协议: {}", protocolName, extension.getProtocolName());
        } else {
            log.warn("未知协议: {}，使用默认 pipeline", protocolName);
            configureDefaultPipeline(pipeline, extension);
        }
    }

    /**
     * 配置 WebSocket Pipeline：同时兼容无子协议原生二进制/文本 WebSocket 客户端、自定义子协议（通配 {@code *}）及 STOMP 子协议。
     */
    private void configureWebSocketPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        pipeline.addLast("httpCodec", new HttpServerCodec());
        pipeline.addLast("aggregator", new HttpObjectAggregator(65536));
        WebSocketServerProtocolConfig wsConfig = WebSocketServerProtocolConfig.newBuilder()
                .websocketPath("/")
                .subprotocols("v12.stomp,v11.stomp,v10.stomp,*")
                .checkStartsWith(true)
                .allowExtensions(true)
                .maxFramePayloadLength(65536)
                .build();
        pipeline.addLast("websocketHandler", new WebSocketServerProtocolHandler(wsConfig));
        pipeline.addLast("wsFrameAggregator", new WebSocketFrameAggregator(65536));
        pipeline.addLast("stompOverWs", new StompOverWebSocketBrokerHandler());
    }

    /**
     * 配置 MQTT Pipeline：Remaining Length 拆包 + Broker 同步握手（CONNECT/PING），无 4 字节长度域。
     */
    private void configureMqttPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        pipeline.addLast("mqttFrameDecoder", new MqttFrameDecoder(MAX_FRAME_LENGTH));
        pipeline.addLast("mqttBroker", mqttBrokerChannelHandler);
    }

    /**
     * 配置 TCP Pipeline：仅长度域拆包/组包，应用层 [1B 类型][数据] 由
     * {@link com.dtc.core.messaging.handler.TcpMessageHandler} 解析。
     */
    private void configureTcpPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        addFrameCodecs(pipeline);
    }

    /**
     * 配置自定义协议 Pipeline。
     */
    private void configureCustomPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        addFrameCodecs(pipeline);
        addProtocolCodecs(pipeline, "custom");
    }

    /**
     * 配置默认 Pipeline（未知协议或未指定扩展时使用）。
     */
    private void configureDefaultPipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension) {
        addFrameCodecs(pipeline);
        if (extension != null) {
            addProtocolCodecs(pipeline, extension.getProtocolName().toLowerCase(Locale.ROOT));
        } else {
            addProtocolCodecs(pipeline, "simple");
        }
    }

    /**
     * 添加长度域帧编解码器（4 字节长度前缀）。
     */
    private void addFrameCodecs(@NotNull ChannelPipeline pipeline) {
        pipeline.addLast("frameDecoder", new LengthFieldBasedFrameDecoder(MAX_FRAME_LENGTH, 0, 4, 0, 4));
        pipeline.addLast("frameEncoder", new LengthFieldPrepender(4));
    }

    /**
     * 添加协议专用消息编解码器。
     */
    private void addProtocolCodecs(@NotNull ChannelPipeline pipeline, @NotNull String protocolName) {
        try {
            CodecFactory.CodecPair codecPair = codecFactory.createCodecPair(protocolName);
            pipeline.addLast(protocolName + "Decoder", codecPair.getDecoder());
            pipeline.addLast(protocolName + "Encoder", codecPair.getEncoder());
        } catch (Exception e) {
            log.warn("Failed to create {} codec, using simple codec", protocolName);
            try {
                CodecFactory.CodecPair codecPair = codecFactory.createCodecPair("simple");
                pipeline.addLast("decoder", codecPair.getDecoder());
                pipeline.addLast("encoder", codecPair.getEncoder());
            } catch (Exception ex) {
                log.error("Failed to create simple codec", ex);
            }
        }
    }
}
