package com.dtc.core.messaging.fixture.scan;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;

import io.netty.channel.ChannelHandlerContext;

@MessageHandler(protocol = "TCP")
public class ScanTestTcpHandler {

    @TcpHandler("ping")
    public String handlePing(ChannelHandlerContext ctx, String data) {
        return "pong";
    }
}
