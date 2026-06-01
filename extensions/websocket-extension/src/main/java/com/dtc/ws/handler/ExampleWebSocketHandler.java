package com.dtc.ws.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.WebSocketHandler;
import com.dtc.core.network.websocket.WebSocketMessageHelper;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@MessageHandler(protocol = "WebSocket")
@Singleton
public class ExampleWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ExampleWebSocketHandler.class);

    private final WebSocketMessageHelper webSocketMessageHelper;

    @Inject
    public ExampleWebSocketHandler(WebSocketMessageHelper webSocketMessageHelper) {
        this.webSocketMessageHelper = webSocketMessageHelper;
    }

    @WebSocketHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        log.info("Received WebSocket ping");
        webSocketMessageHelper.sendTextMessage(ctx, "pong");
    }

    @WebSocketHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, String data) {
        log.info("Received WebSocket hello");
        webSocketMessageHelper.sendTextMessage(ctx, "Hello from WebSocket Server!");
    }

    @WebSocketHandler("game:heartbeat")
    public void handleHeartbeat(ChannelHandlerContext ctx, String data) {
        webSocketMessageHelper.sendTextMessage(ctx, "ok");
    }
}
