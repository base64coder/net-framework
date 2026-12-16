package com.dtc.core.messaging.fixture.udp;

import java.net.InetSocketAddress;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.UdpHandler;

import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "UDP")
public class GatewayUdpHandler {

    @UdpHandler("ping")
    public String ping(ChannelHandlerContext ctx, InetSocketAddress sender, String data, byte[] raw) {
        return "pong";
    }

    @UdpHandler("hello")
    public String hello(ChannelHandlerContext ctx, InetSocketAddress sender, String data, byte[] raw) {
        return "Hello from UDP Gateway!";
    }

    @UdpHandler("cmd:*")
    public String command(ChannelHandlerContext ctx, InetSocketAddress sender, String data, byte[] raw) {
        return "cmd:" + data.substring("cmd:".length());
    }
}
