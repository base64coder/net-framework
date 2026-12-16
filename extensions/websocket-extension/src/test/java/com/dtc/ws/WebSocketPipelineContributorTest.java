package com.dtc.ws;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import com.dtc.api.spi.ProtocolPipelineContributor;
import io.netty.channel.embedded.EmbeddedChannel;

class WebSocketPipelineContributorTest {

    @Test
    void registersHttpWebSocketFrameAggregatorAndStompHandlersInOrder() {
        boolean found = ServiceLoader.load(ProtocolPipelineContributor.class).stream()
                .map(ServiceLoader.Provider::get)
                .anyMatch(c -> "websocket".equals(c.protocolName()) && c instanceof WebSocketPipelineContributor);
        assertTrue(found);

        EmbeddedChannel ch = new EmbeddedChannel();
        new WebSocketPipelineContributor().configurePipeline(ch.pipeline(), null);
        assertNotNull(ch.pipeline().get("httpCodec"));
        assertNotNull(ch.pipeline().get("aggregator"));
        assertNotNull(ch.pipeline().get("websocketHandler"));
        assertNotNull(ch.pipeline().get("wsFrameAggregator"));
        assertNotNull(ch.pipeline().get("stompOverWs"));

        List<String> names = ch.pipeline().names();
        assertTrue(names.indexOf("websocketHandler") < names.indexOf("wsFrameAggregator"));
        assertTrue(names.indexOf("wsFrameAggregator") < names.indexOf("stompOverWs"));

        // handlerAdded() inserts these package-private handlers before websocketHandler.
        String handshake = "io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandshakeHandler";
        String utf8 = "io.netty.handler.codec.http.websocketx.Utf8FrameValidator";
        assertTrue(names.contains(handshake));
        assertTrue(names.contains(utf8));
        assertTrue(names.indexOf(handshake) < names.indexOf("websocketHandler"));
        assertTrue(names.indexOf(utf8) < names.indexOf("websocketHandler"));
        long nonDefault = names.stream().filter(n -> !n.startsWith("DefaultChannelPipeline")).count();
        assertTrue(nonDefault >= 5);
        ch.finishAndReleaseAll();
    }
}
