package com.dtc.core.messaging.tcp;

import java.nio.charset.StandardCharsets;

import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.network.exception.GlobalExceptionHandler;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.dtc.core.network.response.ApiResponseConverter;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.dtc.core.network.tcp.TcpFraming;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;

/**
 * TCP 集成/性能测试共用装配与帧读写工具。
 */
public final class TcpTestSupport {

    private static final class TestChannelHandler extends ChannelInboundHandlerAdapter {
    }

    private TcpTestSupport() {
    }

    public static TcpMessageHandler createTcpMessageHandler(MessageHandlerRegistry registry) {
        ObjectMapper objectMapper = new ObjectMapper();
        I18nMessageHandler i18n = org.mockito.Mockito.mock(I18nMessageHandler.class);
        GlobalExceptionHandler globalExceptionHandler = new GlobalExceptionHandler();
        ApiResponseConverter apiResponseConverter = new ApiResponseConverter(objectMapper, i18n);
        ResponseEnvelopeSupport envelopeSupport = new ResponseEnvelopeSupport(
                globalExceptionHandler, apiResponseConverter);
        NetworkMessageExceptionSupport exceptionSupport = new NetworkMessageExceptionSupport(envelopeSupport);
        return new TcpMessageHandler(registry, exceptionSupport, envelopeSupport);
    }

    public static EmbeddedChannel newChannel() {
        return new EmbeddedChannel(new TestChannelHandler());
    }

    private static ChannelHandlerContext channelContext(EmbeddedChannel channel) {
        ChannelHandlerContext ctx = channel.pipeline().context(TestChannelHandler.class);
        if (ctx == null) {
            throw new IllegalStateException("EmbeddedChannel missing TestChannelHandler");
        }
        return ctx;
    }

    public static void dispatch(TcpMessageHandler handler, EmbeddedChannel channel, NetworkMessageEvent event) {
        handler.handleMessage(event);
        channel.runPendingTasks();
    }

    public static void dispatch(TcpMessageHandler handler, EmbeddedChannel channel, String command) {
        dispatch(handler, channel, dataEvent(channel, command));
    }

    public static NetworkMessageEvent dataEvent(EmbeddedChannel channel, String command) {
        ByteBuf payload = Unpooled.buffer(1 + command.length());
        payload.writeByte(TcpFraming.TYPE_DATA);
        payload.writeBytes(command.getBytes(StandardCharsets.UTF_8));
        ChannelHandlerContext ctx = channelContext(channel);
        return NetworkMessageEvent.builder()
                .eventId("test-" + System.nanoTime())
                .protocolType("TCP")
                .clientId("test-client")
                .message(payload)
                .channelContext(ctx)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    public static NetworkMessageEvent heartbeatEvent(EmbeddedChannel channel) {
        ByteBuf payload = Unpooled.buffer(1);
        payload.writeByte(TcpFraming.TYPE_HEARTBEAT);
        return NetworkMessageEvent.builder()
                .eventId("hb-" + System.nanoTime())
                .protocolType("TCP")
                .message(payload)
                .channelContext(channelContext(channel))
                .build();
    }

    /** 读取出站应用层帧（无 4 字节长度前缀）。 */
    public static byte[] readOutboundFrame(EmbeddedChannel channel) {
        ByteBuf out = channel.readOutbound();
        if (out == null) {
            return null;
        }
        try {
            byte[] bytes = new byte[out.readableBytes()];
            out.readBytes(bytes);
            return bytes;
        } finally {
            out.release();
        }
    }

    public static String readOutboundDataBody(EmbeddedChannel channel) {
        byte[] frame = readOutboundFrame(channel);
        if (frame == null || frame.length < 1) {
            return null;
        }
        if (frame[0] != TcpFraming.TYPE_DATA) {
            throw new IllegalStateException("expected data frame 0x02, got 0x"
                    + Integer.toHexString(frame[0] & 0xFF));
        }
        return new String(frame, 1, frame.length - 1, StandardCharsets.UTF_8);
    }

    public static byte readOutboundType(EmbeddedChannel channel) {
        byte[] frame = readOutboundFrame(channel);
        if (frame == null || frame.length < 1) {
            throw new IllegalStateException("no outbound frame");
        }
        return frame[0];
    }
}
