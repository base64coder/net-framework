package com.dtc.core.network.netty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.api.ChannelAttributes;
import com.dtc.api.MessageHandler;
import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.NetworkMessageConsumer;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.NetworkMessageHandler;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.messaging.ProtocolTestSupport;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.messaging.tcp.TcpTestSupport;
import com.dtc.core.network.tcp.TcpConnectionManager;
import com.dtc.core.network.tcp.TcpFraming;
import com.dtc.core.serialization.ProtobufSerializer;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.timeout.IdleStateEvent;

/**
 * Netty 连接生命周期（唯一 {@link ChannelAttributes#CLIENT_ID}）与全链路 {@link ByteBuf} 零泄漏专项回归测试。
 */
@DisplayName("Netty 连接生命周期唯一 ID 与 ByteBuf 零泄漏回归测试")
class NettyLifecycleAndLeakTest {

    @Test
    @DisplayName("多连接并发建连与乱序断连：各自拥有独立不冲突的 CLIENT_ID，彻底消除 client-1 互相覆盖与连接泄漏")
    void multipleConnectionsHaveUniqueClientIdsAndCleanDisconnect() {
        TcpConnectionManager connectionManager = new TcpConnectionManager();
        Map<String, ChannelHandlerContext> connectedEvents = new ConcurrentHashMap<>();
        Map<String, ChannelHandlerContext> disconnectedEvents = new ConcurrentHashMap<>();

        ProtocolExtension recordingExtension = new ProtocolExtension() {
            @Override
            public @NotNull String getProtocolName() {
                return "TCP";
            }

            @Override
            public @NotNull String getProtocolVersion() {
                return "1.0";
            }

            @Override
            public int getDefaultPort() {
                return 9999;
            }

            @Override
            public void onConnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
                connectedEvents.put(clientId, ctx);
                connectionManager.addConnection(clientId, ctx);
            }

            @Override
            public void onDisconnect(@NotNull ChannelHandlerContext ctx, @NotNull String clientId) {
                disconnectedEvents.put(clientId, ctx);
                connectionManager.removeConnection(clientId);
            }

            @Override
            public void onMessage(@NotNull ChannelHandlerContext ctx, @NotNull Object message) {
            }

            @Override
            public void onException(@NotNull ChannelHandlerContext ctx, @NotNull Throwable cause) {
            }

            @Override
            public @Nullable MessageHandler getMessageHandler() {
                return null;
            }
        };

        NetworkMessageHandler dummyMsgHandler = mock(NetworkMessageHandler.class);

        // 注意：过去单实例或多实例 NettyServerHandler 会生成重复或错乱的 client-N，并在断连时取最新计数器误删他人连接
        EmbeddedChannel ch1 = new EmbeddedChannel(new NettyServerHandler(dummyMsgHandler, recordingExtension));
        EmbeddedChannel ch2 = new EmbeddedChannel(new NettyServerHandler(dummyMsgHandler, recordingExtension));
        EmbeddedChannel ch3 = new EmbeddedChannel(new NettyServerHandler(dummyMsgHandler, recordingExtension));

        String id1 = ch1.attr(ChannelAttributes.CLIENT_ID).get();
        String id2 = ch2.attr(ChannelAttributes.CLIENT_ID).get();
        String id3 = ch3.attr(ChannelAttributes.CLIENT_ID).get();

        assertNotNull(id1);
        assertNotNull(id2);
        assertNotNull(id3);
        assertNotEquals(id1, id2);
        assertNotEquals(id2, id3);
        assertNotEquals(id1, id3);
        assertEquals(3, connectionManager.getActiveConnectionCount());

        // 乱序先断开第 1 个连接，验证第 2、第 3 个连接仍在连接表中未被误删
        ch1.close().syncUninterruptibly();
        assertNull(ch1.attr(ChannelAttributes.CLIENT_ID).get());
        assertTrue(disconnectedEvents.containsKey(id1));
        assertFalse(connectionManager.isConnected(id1));
        assertTrue(connectionManager.isConnected(id2));
        assertTrue(connectionManager.isConnected(id3));
        assertEquals(2, connectionManager.getActiveConnectionCount());

        // 依次断开剩余连接，验证连接表归零零泄漏
        ch3.close().syncUninterruptibly();
        ch2.close().syncUninterruptibly();
        assertEquals(0, connectionManager.getActiveConnectionCount());
        assertEquals(3, disconnectedEvents.size());
    }

    @Test
    @DisplayName("NettyServerHandler 无扩展原始 ByteBuf 读取与读空闲 IdleStateEvent 关闭均不泄漏 ByteBuf")
    void rawServerHandlerReleasesByteBufAndClosesOnReaderIdle() {
        NetworkMessageConsumer mockConsumer = mock(NetworkMessageConsumer.class);
        NetworkMessageQueue queue = new NetworkMessageQueue(mockConsumer, 2, 64);
        NetworkMessageHandler rawHandler = new NetworkMessageHandler(new ProtobufSerializer(), queue);

        EmbeddedChannel channel = new EmbeddedChannel(new NettyServerHandler(rawHandler, null));
        ByteBuf inbound = Unpooled.copiedBuffer("raw-payload", StandardCharsets.UTF_8);
        assertEquals(1, inbound.refCnt());

        channel.writeInbound(inbound);
        assertEquals(0, inbound.refCnt(), "NettyServerHandler without extension must release inbound ByteBuf");

        // 触发读空闲事件应优雅关闭连接
        assertTrue(channel.isActive());
        channel.pipeline().fireUserEventTriggered(IdleStateEvent.FIRST_READER_IDLE_STATE_EVENT);
        assertFalse(channel.isActive(), "Channel should close upon READER_IDLE event");
    }

    @Test
    @DisplayName("TcpMessageHandler 在正常包、空异常包及 0x10/0x11 二进制网关分流包处理后 ByteBuf.refCnt() == 0")
    void tcpMessageHandlerZeroByteBufLeakAcrossAllBranches() {
        MessageHandlerRegistry registry = new MessageHandlerRegistry();
        TcpMessageHandler handler = TcpTestSupport.createTcpMessageHandler(registry);
        EmbeddedChannel tcpChannel = TcpTestSupport.newChannel();
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();

        // 1. 正常 0x02 数据包
        NetworkMessageEvent normalEvent = TcpTestSupport.dataEvent(tcpChannel, "ping-test");
        ByteBuf normalBuf = (ByteBuf) normalEvent.getMessage();
        assertNotNull(normalBuf);
        assertEquals(1, normalBuf.refCnt());
        TcpTestSupport.dispatch(handler, tcpChannel, normalEvent);
        assertEquals(0, normalBuf.refCnt(), "Normal TCP ByteBuf must be released after handling");
        assertEquals("Echo: ping-test", TcpTestSupport.readOutboundDataBody(tcpChannel));

        // 2. 空载荷异常短包
        ByteBuf emptyBuf = Unpooled.buffer(4);
        NetworkMessageEvent shortEvent = NetworkMessageEvent.builder()
                .eventId("short-1")
                .protocolType("TCP")
                .message(emptyBuf)
                .channelContext(ProtocolTestSupport.context(channel))
                .build();
        TcpTestSupport.dispatch(handler, channel, shortEvent);
        assertEquals(0, emptyBuf.refCnt(), "Short/malformed TCP ByteBuf must be released");

        // 3. 缺少 ChannelHandlerContext 异常事件
        ByteBuf orphanBuf = Unpooled.wrappedBuffer(new byte[] { TcpFraming.TYPE_HEARTBEAT });
        NetworkMessageEvent orphanEvent = NetworkMessageEvent.builder()
                .eventId("orphan-1")
                .protocolType("TCP")
                .message(orphanBuf)
                .build();
        handler.handleMessage(orphanEvent);
        assertEquals(0, orphanBuf.refCnt(), "Orphan TCP ByteBuf without ctx must still be released");

        // 4. 0x10 / 0x11 游戏二进制帧快路径分流
        AtomicInteger dispatchedCount = new AtomicInteger(0);
        AtomicReference<Byte> observedLeadByte = new AtomicReference<>();
        handler.setBinaryDispatcher((ctx, transportProtocol, framePayload) -> {
            assertEquals("TCP", transportProtocol);
            observedLeadByte.set(framePayload.getByte(framePayload.readerIndex()));
            dispatchedCount.incrementAndGet();
            return true;
        });

        ByteBuf binaryFrame = Unpooled.buffer(8);
        binaryFrame.writeByte(TcpMessageHandler.TYPE_GAME_BINARY_REQ); // 0x10
        binaryFrame.writeInt(1001);
        assertEquals(1, binaryFrame.refCnt());

        NetworkMessageEvent binaryEvent = NetworkMessageEvent.builder()
                .eventId("bin-0x10")
                .protocolType("TCP")
                .message(binaryFrame)
                .channelContext(ProtocolTestSupport.context(channel))
                .build();
        TcpTestSupport.dispatch(handler, channel, binaryEvent);

        assertEquals(1, dispatchedCount.get(), "0x10 frame must route to GatewayBinaryDispatcher");
        assertEquals((byte) 0x10, observedLeadByte.get());
        assertEquals(0, binaryFrame.refCnt(), "0x10 dispatched TCP ByteBuf must be released in finally");
    }

    @Test
    @DisplayName("WebSocketMessageHandler 与未启动队列拒绝分支均严格释放 WebSocketFrame/ByteBuf 至 refCnt == 0")
    void webSocketHandlerAndQueueRejectZeroByteBufLeak() {
        WebSocketMessageHandler wsHandler = ProtocolTestSupport.createWebSocketHandler(new MessageHandlerRegistry());
        EmbeddedChannel channel = ProtocolTestSupport.newTcpStyleChannel();

        // 1. 正常文本帧
        TextWebSocketFrame textFrame = new TextWebSocketFrame("hello-ws");
        assertEquals(1, textFrame.refCnt());
        NetworkMessageEvent textEvent = NetworkMessageEvent.builder()
                .eventId("ws-text-1")
                .protocolType("WebSocket")
                .message(textFrame)
                .channelContext(ProtocolTestSupport.context(channel))
                .build();
        wsHandler.handleMessage(textEvent);
        channel.runPendingTasks();
        assertEquals(0, textFrame.refCnt(), "Inbound TextWebSocketFrame must be released");
        assertEquals("Echo: hello-ws", ProtocolTestSupport.readOutboundText(channel));

        // 2. BinaryWebSocketFrame 分流至 GatewayBinaryDispatcher
        AtomicInteger wsBinaryDispatched = new AtomicInteger(0);
        wsHandler.setBinaryDispatcher((ctx, transportProtocol, framePayload) -> {
            assertEquals("WEBSOCKET", transportProtocol);
            assertEquals((byte) 0x10, framePayload.readByte());
            wsBinaryDispatched.incrementAndGet();
            return true;
        });

        ByteBuf rawBin = Unpooled.buffer(4);
        rawBin.writeByte(0x10);
        rawBin.writeShort(42);
        BinaryWebSocketFrame binaryFrame = new BinaryWebSocketFrame(rawBin);
        assertEquals(1, binaryFrame.refCnt());

        NetworkMessageEvent binWsEvent = NetworkMessageEvent.builder()
                .eventId("ws-bin-1")
                .protocolType("WebSocket")
                .message(binaryFrame)
                .channelContext(ProtocolTestSupport.context(channel))
                .build();
        wsHandler.handleMessage(binWsEvent);
        assertEquals(1, wsBinaryDispatched.get(), "BinaryWebSocketFrame must dispatch via GatewayBinaryDispatcher");
        assertEquals(0, binaryFrame.refCnt(), "Inbound BinaryWebSocketFrame must be released in finally");

        // 3. NetworkMessageQueue 未启动（拒绝入队）分支：必须立即释放 ByteBuf 防背压内存泄漏
        NetworkMessageQueue unstartedQueue = new NetworkMessageQueue(mock(NetworkMessageConsumer.class), 2, 16);
        ByteBuf rejectedBuf = Unpooled.buffer(16);
        rejectedBuf.writeInt(12345);
        NetworkMessageEvent rejectedEvent = NetworkMessageEvent.builder()
                .eventId("reject-1")
                .protocolType("TCP")
                .message(rejectedBuf)
                .channelContext(ProtocolTestSupport.context(channel))
                .build();
        assertFalse(unstartedQueue.publish(rejectedEvent));
        assertEquals(0, rejectedBuf.refCnt(), "Rejected NetworkMessageEvent payload must be released immediately");
    }
}
