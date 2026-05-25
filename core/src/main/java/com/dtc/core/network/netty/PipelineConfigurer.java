package com.dtc.core.network.netty;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.netty.codec.CodecFactory;
import com.dtc.core.network.netty.stomp.StompOverWebSocketBrokerHandler;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpRequestDecoder;
import io.netty.handler.codec.http.HttpResponseEncoder;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.stream.ChunkedWriteHandler;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Netty Pipeline 配置器。
 * <p>按协议类型（HTTP、WebSocket、MQTT、TCP、Custom 等）为 Channel 装配编解码与业务 Handler 链。
 *
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class PipelineConfigurer {

    private static final Logger log = LoggerFactory.getLogger(PipelineConfigurer.class);
    private static final int MAX_FRAME_LENGTH = 1024 * 1024; // 1MB

    private final CodecFactory codecFactory;
    private final Map<String, BiConsumer<ChannelPipeline, ProtocolExtension>> pipelineConfigurers;

    @Inject
    public PipelineConfigurer(@NotNull CodecFactory codecFactory) {
        this.codecFactory = codecFactory;
        this.pipelineConfigurers = initializePipelineConfigurers();
    }

    /**
     * 初始化各协议对应的 Pipeline 配置函数映射。
     */
    @NotNull
    private Map<String, BiConsumer<ChannelPipeline, ProtocolExtension>> initializePipelineConfigurers() {
        return Map.of(
                "http", this::configureHttpPipeline,
                "websocket", this::configureWebSocketPipeline,
                "mqtt", this::configureMqttPipeline,
                "tcp", this::configureTcpPipeline,
                "customprotocol", this::configureCustomPipeline);
    }

    /**
     * 根据扩展的协议名称配置 Channel Pipeline。
     */
    public void configurePipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension) {
        if (extension == null) {
            configureDefaultPipeline(pipeline, null);
            return;
        }

        String protocolName = extension.getProtocolName().toLowerCase();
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
     * 配置 HTTP Pipeline。
     */
    private void configureHttpPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        int timeoutSeconds = 300;
        pipeline.addLast("httpRequestDecoder", new HttpRequestDecoder());
        pipeline.addLast("httpResponseEncoder", new HttpResponseEncoder());
        pipeline.addLast("httpObjectAggregator", new HttpObjectAggregator(65536));
        pipeline.addLast(new ChunkedWriteHandler());
        pipeline.addLast(new ReadTimeoutHandler(timeoutSeconds));
        pipeline.addLast(new WriteTimeoutHandler(timeoutSeconds));
    }

    /**
     * 配置 WebSocket Pipeline。
     */
    private void configureWebSocketPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        pipeline.addLast("httpCodec", new io.netty.handler.codec.http.HttpServerCodec());
        pipeline.addLast("aggregator", new HttpObjectAggregator(65536));
        // 协商 STOMP 子协议（与 stomp.js / Spring 客户端一致），并在帧层提供简易 broker（topic / 前缀订阅）
        pipeline.addLast("websocketHandler", new WebSocketServerProtocolHandler("/",
                "v12.stomp,v11.stomp,v10.stomp", false, 65536));
        pipeline.addLast("stompOverWs", new StompOverWebSocketBrokerHandler());
    }

    /**
     * 配置 MQTT Pipeline。
     */
    private void configureMqttPipeline(@NotNull ChannelPipeline pipeline, @NotNull ProtocolExtension extension) {
        addFrameCodecs(pipeline);
        addProtocolCodecs(pipeline, "mqtt");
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
            addProtocolCodecs(pipeline, extension.getProtocolName().toLowerCase());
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
