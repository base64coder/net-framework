package com.dtc.core.messaging.fixture.websocket;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.WebSocketHandler;

import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "WebSocket")
public class GatewayWebSocketHandler {

    @WebSocketHandler("ping")
    public String ping(ChannelHandlerContext ctx, String data) {
        return "pong";
    }

    @WebSocketHandler("hello")
    public String hello(ChannelHandlerContext ctx, String data) {
        return "Hello from WebSocket Gateway!";
    }

    @WebSocketHandler("game:heartbeat")
    public String heartbeat(ChannelHandlerContext ctx, String data) {
        return "ok";
    }
}
