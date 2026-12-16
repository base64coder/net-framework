package com.dtc.samples.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.WebSocketHandler;
import io.netty.channel.ChannelHandlerContext;

/**
 * WebSocket 文本帧示例处理器（自生产 {@code websocket-extension} 剥离至独立演示模块）
 */
@MessageHandler(protocol = "WebSocket", value = "sampleWebSocketHandler")
public class SampleWebSocketHandler {

    @WebSocketHandler(value = "ping", priority = 1)
    public String handlePing(ChannelHandlerContext ctx, String text) {
        return "ws-pong";
    }

    @WebSocketHandler(value = "chat:*", priority = 10)
    public String handleChat(ChannelHandlerContext ctx, String text) {
        String content = text.length() > 5 ? text.substring(5) : "";
        return "ws-chat:" + content;
    }
}
