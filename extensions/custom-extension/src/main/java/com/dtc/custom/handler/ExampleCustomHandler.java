package com.dtc.custom.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.CustomHandler;
import com.dtc.annotations.web.MessageHandler;
import com.dtc.core.network.custom.CustomMessageHelper;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@MessageHandler(protocol = "Custom")
@Singleton
public class ExampleCustomHandler {

    private static final Logger log = LoggerFactory.getLogger(ExampleCustomHandler.class);

    private final CustomMessageHelper customMessageHelper;

    @Inject
    public ExampleCustomHandler(CustomMessageHelper customMessageHelper) {
        this.customMessageHelper = customMessageHelper;
    }

    @CustomHandler("HELLO")
    public void handleHello(ChannelHandlerContext ctx, String data) {
        log.info("Received Custom HELLO: {}", data);
        customMessageHelper.sendResponse(ctx,
                "{\"type\":\"HELLO\",\"data\":\"Hello from Custom Server!\"}");
    }

    @CustomHandler("DATA")
    public String handleData(ChannelHandlerContext ctx, String data) {
        return "processed:" + data;
    }
}
