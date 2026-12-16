package com.dtc.samples.handler;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import io.netty.channel.ChannelHandlerContext;

/**
 * TCP 文本/控制协议示例处理器（自生产 {@code tcp-extension} 剥离至独立演示模块）
 */
@MessageHandler(protocol = "TCP", value = "sampleTcpHandler")
public class SampleTcpHandler {

    @TcpHandler(value = "ping", priority = 1)
    public String handlePing(ChannelHandlerContext ctx, String message) {
        return "pong";
    }

    @TcpHandler(value = "echo:*", priority = 10)
    public String handleEcho(ChannelHandlerContext ctx, String message) {
        String body = message.length() > 5 ? message.substring(5) : "";
        return "tcp-echo:" + body;
    }
}
