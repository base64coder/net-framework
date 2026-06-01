package com.dtc.core.messaging.fixture.custom;

import com.dtc.annotations.web.CustomHandler;
import com.dtc.annotations.web.MessageHandler;

import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "Custom")
public class GatewayCustomHandler {

    @CustomHandler("HELLO")
    public String hello(ChannelHandlerContext ctx, String data) {
        return "Hello from Custom Gateway!";
    }

    @CustomHandler("DATA")
    public String data(ChannelHandlerContext ctx, String data) {
        return "processed:" + data;
    }
}
