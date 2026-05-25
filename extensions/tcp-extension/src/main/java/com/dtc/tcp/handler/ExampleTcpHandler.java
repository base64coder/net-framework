package com.dtc.tcp.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.core.network.tcp.TcpMessageHelper;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * TCP message handler example
 * This is an example handler for processing TCP messages using annotation-driven approach
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@MessageHandler(protocol = "TCP")
@Singleton
public class ExampleTcpHandler {
    
    private static final Logger log = LoggerFactory.getLogger(ExampleTcpHandler.class);
    
    private final TcpMessageHelper tcpMessageHelper;
    
    @Inject
    public ExampleTcpHandler(TcpMessageHelper tcpMessageHelper) {
        this.tcpMessageHelper = tcpMessageHelper;
    }
    
    /**
     * Handle ping message
     */
    @TcpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, String data) {
        log.info("Received ping, responding with pong");
        tcpMessageHelper.sendDataResponse(ctx, "pong");
    }
    
    /**
     * Handle hello message
     */
    @TcpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, String data) {
        log.info("Received hello");
        tcpMessageHelper.sendDataResponse(ctx, "Hello from TCP Server!");
    }
    
    /**
     * Handle login message using regex pattern
     */
    @TcpHandler("^login:.*")
    public void handleLogin(ChannelHandlerContext ctx, String data) {
        String username = data.substring(6); // Remove "login:" prefix
        log.info("User {} is logging in", username);
        tcpMessageHelper.sendDataResponse(ctx, "Login successful: " + username);
    }
    
    /**
     * Default handler for all messages
     */
    @TcpHandler
    public void handleDefault(ChannelHandlerContext ctx, String data) {
        log.debug("Received default message: {}", data);
        tcpMessageHelper.sendDataResponse(ctx, "Echo: " + data);
    }
}
