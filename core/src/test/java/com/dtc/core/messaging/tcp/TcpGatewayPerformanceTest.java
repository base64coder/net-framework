package com.dtc.core.messaging.tcp;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.dtc.core.bootstrap.ioc.GuiceApplicationContexts;
import com.dtc.core.messaging.MessageHandlerRegistry;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.fixture.game.GatewayGameTcpHandler;
import com.dtc.framework.context.GuiceApplicationContext;
import com.google.inject.AbstractModule;

import io.netty.channel.embedded.EmbeddedChannel;

/**
 * 游戏网关吞吐与延迟粗测（嵌入式，不依赖外部进程）。
 * 联机 RTT：{@code mvn test -pl core -Dtcp.live=true -Dtest=TcpGatewayPerformanceTest#livePingRtt}
 */
@DisplayName("TCP 网关性能粗测")
class TcpGatewayPerformanceTest {

    private static final String HOST = System.getProperty("tcp.live.host", "127.0.0.1");
    private static final int PORT = Integer.getInteger("tcp.live.port", 9999);

    @Test
    @DisplayName("嵌入式：5000 次 game:heartbeat 平均延迟 < 5ms")
    void embeddedThroughput() {
        GuiceApplicationContext context = GuiceApplicationContexts.create(new AbstractModule() {
            @Override
            protected void configure() {
            }
        });
        MessageHandlerRegistry registry = new MessageHandlerRegistry();
        registry.scanAndRegister(
                context.getInjector(),
                GatewayGameTcpHandler.class.getPackageName(),
                GatewayGameTcpHandler.class.getClassLoader());
        TcpMessageHandler handler = TcpTestSupport.createTcpMessageHandler(registry);

        int iterations = 5_000;
        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            EmbeddedChannel channel = TcpTestSupport.newChannel();
            TcpTestSupport.dispatch(handler, channel, "game:heartbeat");
            TcpTestSupport.readOutboundDataBody(channel);
            channel.finish();
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        double avgMs = (double) elapsedMs / iterations;

        assertTrue(avgMs < 5.0,
                () -> "avg latency " + avgMs + "ms exceeds 5ms (total " + elapsedMs + "ms)");
    }

    @Test
    @EnabledIfSystemProperty(named = "tcp.live", matches = "true")
    @DisplayName("联机：200 次 ping RTT 平均 < 20ms")
    void livePingRtt() throws Exception {
        assumeTrue(TcpFramingClient.isPortOpen(HOST, PORT));

        int samples = 200;
        long totalNs = 0;
        try (TcpFramingClient client = new TcpFramingClient(HOST, PORT)) {
            client.drainWelcome();
            for (int i = 0; i < samples; i++) {
                long t0 = System.nanoTime();
                client.sendData("ping");
                client.recvFrame();
                totalNs += System.nanoTime() - t0;
            }
        }
        double avgMs = totalNs / (double) samples / 1_000_000.0;
        assertTrue(avgMs < 20.0, () -> "live ping RTT avg " + avgMs + "ms exceeds 20ms");
    }
}
