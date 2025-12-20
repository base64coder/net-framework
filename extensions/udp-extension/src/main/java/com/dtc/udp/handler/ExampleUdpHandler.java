package com.dtc.udp.handler;

import java.net.InetSocketAddress;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.UdpHandler;
import com.dtc.core.network.udp.UdpMessageHelper;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * UDP message handler example
 * This is an example handler for processing UDP messages using annotation-driven approach
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@MessageHandler(protocol = "UDP")
@Singleton
public class ExampleUdpHandler {
    
    private static final Logger log = LoggerFactory.getLogger(ExampleUdpHandler.class);
    
    private final UdpMessageHelper udpMessageHelper;
    
    @Inject
    public ExampleUdpHandler(UdpMessageHelper udpMessageHelper) {
        this.udpMessageHelper = udpMessageHelper;
    }
    
    /**
     * Handle ping message
     */
    @UdpHandler("ping")
    public void handlePing(ChannelHandlerContext ctx, 
                          InetSocketAddress sender, 
                          String data, 
                          byte[] binaryData) {
        log.info("Received ping from {}, responding with pong", sender);
        udpMessageHelper.sendResponse(ctx, sender, "pong");
    }
    
    /**
     * Handle hello message
     */
    @UdpHandler("hello")
    public void handleHello(ChannelHandlerContext ctx, 
                            InetSocketAddress sender, 
                            String data, 
                            byte[] binaryData) {
        log.info("Received hello from {}", sender);
        udpMessageHelper.sendResponse(ctx, sender, "Hello from UDP Server!");
    }
    
    /**
     * Handle command messages starting with "cmd:"
     */
    @UdpHandler("cmd:*")
    public void handleCommand(ChannelHandlerContext ctx, 
                              InetSocketAddress sender, 
                              String data, 
                              byte[] binaryData) {
        String command = data.substring(4); // Remove "cmd:" prefix
        log.info("Received command from {}: {}", sender, command);
        
        // Process command logic
        String response = "Command executed: " + command;
        udpMessageHelper.sendResponse(ctx, sender, response);
    }
    
    /**
     * Default handler for all messages that don't match other handlers
     */
    @UdpHandler
    public void handleDefault(ChannelHandlerContext ctx, 
                             InetSocketAddress sender, 
                             String data, 
                             byte[] binaryData) {
        log.debug("Received default message from {}: {}", sender, data);
        udpMessageHelper.sendResponse(ctx, sender, "Echo: " + data);
    }
}
