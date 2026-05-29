package com.dtc.core.messaging.fixture.routing;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;

import io.netty.channel.ChannelHandlerContext;

/**
 * 路由优先级与多种匹配模式（测试 fixture）。
 */
@MessageHandler(protocol = "TCP")
public class GatewayRoutingTcpHandler {

    @TcpHandler("exact")
    public String exact(ChannelHandlerContext ctx, String data) {
        return "route:exact";
    }

    @TcpHandler("prefix:*")
    public String prefix(ChannelHandlerContext ctx, String data) {
        return "route:prefix";
    }

    @TcpHandler("^regex:.*")
    public String regex(ChannelHandlerContext ctx, String data) {
        return "route:regex";
    }

    @TcpHandler(priority = 10)
    public String lowPriorityDefault(ChannelHandlerContext ctx, String data) {
        return "route:default-low";
    }

    @TcpHandler(priority = 1)
    public String highPriorityDefault(ChannelHandlerContext ctx, String data) {
        return "route:default-high";
    }
}
