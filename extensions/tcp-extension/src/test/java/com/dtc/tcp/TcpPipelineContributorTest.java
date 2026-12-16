package com.dtc.tcp;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import com.dtc.api.ChannelAttributes;
import com.dtc.api.spi.ProtocolPipelineContributor;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.messaging.NetworkMessageQueue;
import com.dtc.core.network.tcp.TcpConnectionManager;
import com.dtc.core.network.tcp.TcpMessageHelper;
import com.dtc.core.network.tcp.TcpProtocolHandler;
import com.dtc.core.network.tcp.TcpServer;
import com.dtc.core.statistics.StatisticsCollector;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;

class TcpPipelineContributorTest {

    @Test
    void registersLengthFieldCodecsAndDiscoversViaServiceLoader() {
        boolean found = ServiceLoader.load(ProtocolPipelineContributor.class).stream()
                .map(ServiceLoader.Provider::get)
                .anyMatch(c -> "tcp".equals(c.protocolName()) && c instanceof TcpPipelineContributor);
        assertTrue(found);

        EmbeddedChannel ch = new EmbeddedChannel();
        new TcpPipelineContributor().configurePipeline(ch.pipeline(), null);
        assertNotNull(ch.pipeline().get("frameDecoder"));
        assertNotNull(ch.pipeline().get("frameEncoder"));
        ch.finishAndReleaseAll();
    }

    @Test
    void onConnectBindsClientIdWithoutSendingDirtyWelcomeBanner() {
        TcpExtension ext = new TcpExtension(
                mock(TcpServer.class),
                mock(TcpMessageHelper.class),
                mock(TcpConnectionManager.class),
                mock(TcpProtocolHandler.class),
                mock(NetworkMessageQueue.class),
                mock(StatisticsCollector.class));

        EmbeddedChannel ch = new EmbeddedChannel(new io.netty.channel.ChannelInboundHandlerAdapter());
        ext.onConnect(ch.pipeline().firstContext(), "tcp-client-42");

        assertEquals("tcp-client-42", ch.attr(ChannelAttributes.CLIENT_ID).get());
        assertNull(ch.readOutbound());
        ch.finishAndReleaseAll();
    }

    @Test
    void onMessageDoesNotDoubleReleaseWhenQueuePublishReleasesOnFalse() {
        NetworkMessageQueue queue = mock(NetworkMessageQueue.class);
        when(queue.publish(any(NetworkMessageEvent.class))).thenAnswer(inv -> {
            NetworkMessageEvent ev = inv.getArgument(0);
            ReferenceCountUtil.safeRelease(ev.getMessage());
            return false;
        });

        TcpExtension ext = new TcpExtension(
                mock(TcpServer.class),
                mock(TcpMessageHelper.class),
                mock(TcpConnectionManager.class),
                mock(TcpProtocolHandler.class),
                queue,
                mock(StatisticsCollector.class));

        EmbeddedChannel ch = new EmbeddedChannel(new io.netty.channel.ChannelInboundHandlerAdapter());
        ByteBuf buf = Unpooled.buffer(8).writeInt(1234);

        assertDoesNotThrow(() -> ext.onMessage(ch.pipeline().firstContext(), buf));
        assertEquals(0, buf.refCnt());
        ch.finishAndReleaseAll();
    }
}
