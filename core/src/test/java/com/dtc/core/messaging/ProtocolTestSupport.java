package com.dtc.core.messaging;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.dtc.core.messaging.handler.CustomMessageHandler;
import com.dtc.core.messaging.handler.MqttMessageHandler;
import com.dtc.core.messaging.handler.UdpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.network.exception.GlobalExceptionHandler;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.dtc.core.network.response.ApiResponseConverter;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.util.ReferenceCounted;

/**
 * 多协议嵌入式测试共用装配。
 */
public final class ProtocolTestSupport {

    private static final class TestChannelHandler extends ChannelInboundHandlerAdapter {
    }

    private static final class TcpStyleChannelHandler extends ChannelInboundHandlerAdapter {
    }

    private ProtocolTestSupport() {
    }

    public static NetworkMessageExceptionSupport createExceptionSupport() {
        ObjectMapper objectMapper = new ObjectMapper();
        I18nMessageHandler i18n = org.mockito.Mockito.mock(I18nMessageHandler.class);
        GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();
        ApiResponseConverter apiResponseConverter = new ApiResponseConverter(objectMapper, i18n);
        ResponseEnvelopeSupport envelopeSupport = new ResponseEnvelopeSupport(
                globalExceptionHandler, apiResponseConverter);
        return new NetworkMessageExceptionSupport(envelopeSupport);
    }

    public static MessageHandlerRegistry scanRegistry(Class<?> fixtureClass) {
        return scanRegistry(emptyContext(), fixtureClass);
    }

    public static MessageHandlerRegistry scanRegistry(
            com.dtc.framework.context.GuiceApplicationContext context, Class<?> fixtureClass) {
        MessageHandlerRegistry registry = new MessageHandlerRegistry();
        registry.scanAndRegister(
                context.getInjector(),
                fixtureClass.getPackageName(),
                fixtureClass.getClassLoader());
        return registry;
    }

    public static com.dtc.framework.context.GuiceApplicationContext emptyContext() {
        return com.dtc.core.bootstrap.ioc.GuiceApplicationContexts.create(new com.google.inject.AbstractModule() {
            @Override
            protected void configure() {
            }
        });
    }

    public static UdpMessageHandler createUdpHandler(MessageHandlerRegistry registry) {
        return new UdpMessageHandler(registry, createExceptionSupport());
    }

    public static WebSocketMessageHandler createWebSocketHandler(MessageHandlerRegistry registry) {
        return new WebSocketMessageHandler(registry, createExceptionSupport());
    }

    public static MqttMessageHandler createMqttHandler(MessageHandlerRegistry registry) {
        return new MqttMessageHandler(registry, createExceptionSupport());
    }

    public static CustomMessageHandler createCustomHandler(MessageHandlerRegistry registry) {
        return new CustomMessageHandler(registry, createExceptionSupport());
    }

    public static final class UdpTestChannel {
        private final EmbeddedChannel channel;

        private UdpTestChannel(EmbeddedChannel channel) {
            this.channel = channel;
        }

        public EmbeddedChannel channel() {
            return channel;
        }

        public String lastReply() {
            channel.runPendingTasks();
            Object out = channel.readOutbound();
            if (out instanceof DatagramPacket packet) {
                try {
                    return packet.content().toString(StandardCharsets.UTF_8);
                } finally {
                    packet.release();
                }
            }
            if (out instanceof ReferenceCounted counted) {
                counted.release();
            }
            return null;
        }
    }

    public static UdpTestChannel newUdpChannel() {
        return new UdpTestChannel(new EmbeddedChannel(new TestChannelHandler()));
    }

    public static EmbeddedChannel newChannel() {
        return newUdpChannel().channel();
    }

    public static ChannelHandlerContext context(EmbeddedChannel channel) {
        ChannelHandlerContext ctx = channel.pipeline().context(TestChannelHandler.class);
        if (ctx == null) {
            ctx = channel.pipeline().context(TcpStyleChannelHandler.class);
        }
        if (ctx == null) {
            throw new IllegalStateException("missing channel handler");
        }
        return ctx;
    }

    public static EmbeddedChannel newTcpStyleChannel() {
        return new EmbeddedChannel(new TcpStyleChannelHandler());
    }

    public static String readUdpReply(UdpTestChannel udpChannel) {
        udpChannel.channel().runPendingTasks();
        return udpChannel.lastReply();
    }

    public static NetworkMessageEvent udpEvent(EmbeddedChannel channel, String text, InetSocketAddress sender) {
        ByteBuf content = Unpooled.copiedBuffer(text, StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(content, sender, sender);
        return NetworkMessageEvent.builder()
                .eventId("udp-" + System.nanoTime())
                .protocolType("UDP")
                .message(packet)
                .channelContext(context(channel))
                .build();
    }

    public static NetworkMessageEvent webSocketEvent(EmbeddedChannel channel, String text) {
        return NetworkMessageEvent.builder()
                .eventId("ws-" + System.nanoTime())
                .protocolType("WebSocket")
                .message(new TextWebSocketFrame(text))
                .channelContext(context(channel))
                .build();
    }

    public static NetworkMessageEvent mqttEvent(EmbeddedChannel channel, byte[] mqttFrame) {
        return NetworkMessageEvent.builder()
                .eventId("mqtt-" + System.nanoTime())
                .protocolType("MQTT")
                .message(Unpooled.wrappedBuffer(mqttFrame))
                .channelContext(context(channel))
                .build();
    }

    public static NetworkMessageEvent customEvent(EmbeddedChannel channel, String json) {
        return NetworkMessageEvent.builder()
                .eventId("custom-" + System.nanoTime())
                .protocolType("Custom")
                .message(json)
                .channelContext(context(channel))
                .build();
    }

    public static String readOutboundText(EmbeddedChannel channel) {
        Object out = channel.readOutbound();
        if (out instanceof TextWebSocketFrame frame) {
            try {
                return frame.text();
            } finally {
                frame.release();
            }
        }
        if (out instanceof String s) {
            return s;
        }
        if (out instanceof ByteBuf buf) {
            try {
                return buf.toString(StandardCharsets.UTF_8);
            } finally {
                buf.release();
            }
        }
        if (out instanceof DatagramPacket packet) {
            try {
                return packet.content().toString(StandardCharsets.UTF_8);
            } finally {
                packet.release();
            }
        }
        if (out instanceof ReferenceCounted counted) {
            counted.release();
        }
        return null;
    }

    public static byte[] readOutboundBytes(EmbeddedChannel channel) {
        Object out = channel.readOutbound();
        if (out instanceof ByteBuf buf) {
            try {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return bytes;
            } finally {
                buf.release();
            }
        }
        if (out instanceof DatagramPacket packet) {
            try {
                ByteBuf content = packet.content();
                byte[] bytes = new byte[content.readableBytes()];
                content.readBytes(bytes);
                return bytes;
            } finally {
                packet.release();
            }
        }
        if (out instanceof ReferenceCounted counted) {
            counted.release();
        }
        return null;
    }
}
