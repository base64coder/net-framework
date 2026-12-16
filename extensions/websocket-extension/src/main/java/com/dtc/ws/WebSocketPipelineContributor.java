package com.dtc.ws;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.spi.ProtocolPipelineContributor;
import com.dtc.core.network.netty.stomp.StompOverWebSocketBrokerHandler;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;

/**
 * WebSocket 协议 Pipeline 装配器。
 * <p>同时兼容无子协议/自定义子协议的二进制与文本游戏 WebSocket 握手（支持任意前缀路径如 {@code /}、{@code /ws}）、
 * 分片帧聚合（{@link WebSocketFrameAggregator} 防止拆碎 {@code 0x10} 游戏二进制帧）以及 STOMP 1.0/1.1/1.2 子协议协商。
 */
public class WebSocketPipelineContributor implements ProtocolPipelineContributor {

    private static final int MAX_CONTENT_AND_FRAME_SIZE = 65536;

    @Override
    @NotNull
    public String protocolName() {
        return "websocket";
    }

    @Override
    public void configurePipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension) {
        WebSocketServerProtocolConfig wsConfig = WebSocketServerProtocolConfig.newBuilder()
                .websocketPath("/")
                .subprotocols("v12.stomp,v11.stomp,v10.stomp,*")
                .allowExtensions(true)
                .maxFramePayloadLength(MAX_CONTENT_AND_FRAME_SIZE)
                .checkStartsWith(true)
                .build();

        pipeline.addLast("httpCodec", new HttpServerCodec());
        pipeline.addLast("aggregator", new HttpObjectAggregator(MAX_CONTENT_AND_FRAME_SIZE));
        pipeline.addLast("websocketHandler", new WebSocketServerProtocolHandler(wsConfig));
        pipeline.addLast("wsFrameAggregator", new WebSocketFrameAggregator(MAX_CONTENT_AND_FRAME_SIZE));
        pipeline.addLast("stompOverWs", new StompOverWebSocketBrokerHandler());
    }
}
