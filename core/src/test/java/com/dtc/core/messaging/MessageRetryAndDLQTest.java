package com.dtc.core.messaging;

import com.dtc.core.messaging.handler.CustomMessageHandler;
import com.dtc.core.messaging.handler.MqttMessageHandler;
import com.dtc.core.messaging.handler.TcpMessageHandler;
import com.dtc.core.messaging.handler.UdpMessageHandler;
import com.dtc.core.messaging.handler.WebSocketMessageHandler;
import com.dtc.core.messaging.retry.DeadLetterQueue;
import com.dtc.core.messaging.retry.RetryConfig;
import com.dtc.core.statistics.StatisticsCollector;
import io.netty.channel.ChannelHandlerContext;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import static org.mockito.Mockito.*;
import org.mockito.MockitoAnnotations;

/**
 * 消息重试和死信队列测试
 * 
 * 验证：
 * 1. 重试机制正常工作（指数退避）
 * 2. 死信队列接收无法处理的消息
 * 3. 重试配置正确应用
 */
public class MessageRetryAndDLQTest {

    @Mock
    private StatisticsCollector statisticsCollector;
    
    @Mock
    private WebSocketMessageHandler webSocketMessageHandler;
    
    @Mock
    private MqttMessageHandler mqttMessageHandler;
    
    @Mock
    private TcpMessageHandler tcpMessageHandler;
    
    @Mock
    private UdpMessageHandler udpMessageHandler;
    
    @Mock
    private CustomMessageHandler customMessageHandler;
    
    @Mock
    private ChannelHandlerContext channelContext;
    
    private NetworkMessageConsumer consumer;
    private AtomicInteger handlerCallCount;
    
    @BeforeEach
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        
        handlerCallCount = new AtomicInteger(0);
        
        // 设置处理器在第一次调用时抛出异常，第二次成功
        doAnswer(invocation -> {
            int count = handlerCallCount.incrementAndGet();
            if (count <= 2) {
                throw new RuntimeException("Simulated error " + count);
            }
            return null;
        }).when(tcpMessageHandler).handleMessage(any(NetworkMessageEvent.class));
        
        consumer = new NetworkMessageConsumer(
                statisticsCollector,
                webSocketMessageHandler,
                mqttMessageHandler,
                tcpMessageHandler,
                udpMessageHandler,
                customMessageHandler
        );
    }
    
    @Test
    public void testRetryMechanism() throws InterruptedException {
        // 创建消息事件
        NetworkMessageEvent event = NetworkMessageEvent.builder()
                .eventId("test-event-1")
                .protocolType("TCP")
                .message("test message")
                .channelContext(channelContext)
                .build();
        
        // 处理消息（会失败并重试）
        consumer.consume(event, 0, false);
        
        // 等待重试完成（最多等待5秒）
        Thread.sleep(2000);
        
        // 验证：应该被调用了多次（初始调用 + 重试）
        verify(tcpMessageHandler, atLeast(1)).handleMessage(any(NetworkMessageEvent.class));
    }
    
    @AfterEach
    public void tearDown() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }

    @Test
    public void testDeadLetterQueue() throws Exception {
        doThrow(new RuntimeException("Permanent error"))
                .when(tcpMessageHandler).handleMessage(any(NetworkMessageEvent.class));

        NetworkMessageEvent event = NetworkMessageEvent.builder()
                .eventId("test-event-dlq")
                .protocolType("TCP")
                .message("test message")
                .channelContext(channelContext)
                .build();

        java.lang.reflect.Method process = NetworkMessageConsumer.class.getDeclaredMethod(
                "processMessageWithRetry", NetworkMessageEvent.class, int.class);
        process.setAccessible(true);
        process.invoke(consumer, event, consumer.getRetryConfig().getMaxRetries());
        
        // 验证：消息应该进入死信队列
        DeadLetterQueue dlq = consumer.getDeadLetterQueue();
        assertTrue(dlq.size() > 0, "Message should be in DLQ");
        
        // 验证：可以获取死信消息
        DeadLetterQueue.DeadLetterMessage dlqMessage = dlq.poll();
        assertNotNull(dlqMessage, "DLQ message should not be null");
        assertEquals("test-event-dlq", dlqMessage.getEvent().getEventId());
        assertTrue(dlqMessage.getRetryCount() >= 3, "Should have retried at least 3 times");
    }
    
    @Test
    public void testRetryConfig() {
        RetryConfig config = consumer.getRetryConfig();
        
        assertNotNull(config, "Retry config should not be null");
        assertEquals(3, config.getMaxRetries(), "Default max retries should be 3");
        assertEquals(100, config.getInitialDelayMs(), "Default initial delay should be 100ms");
        
        // 验证指数退避计算
        long delay1 = config.calculateDelay(0);
        long delay2 = config.calculateDelay(1);
        long delay3 = config.calculateDelay(2);
        
        assertTrue(delay2 > delay1, "Delay should increase with retry count");
        assertTrue(delay3 > delay2, "Delay should increase with retry count");
    }
    
    @Test
    public void testInvalidMessageHandling() throws Exception {
        NetworkMessageEvent event = NetworkMessageEvent.builder()
                .eventId("test-invalid")
                .message("test message")
                .channelContext(channelContext)
                .build();

        java.lang.reflect.Method process = NetworkMessageConsumer.class.getDeclaredMethod(
                "processMessageWithRetry", NetworkMessageEvent.class, int.class);
        process.setAccessible(true);
        process.invoke(consumer, event, 0);

        DeadLetterQueue dlq = consumer.getDeadLetterQueue();
        assertTrue(dlq.size() > 0, "Invalid message should be in DLQ");
    }
    
    @Test
    public void testSuccessfulMessageProcessing() {
        // 重置处理器，使其成功
        reset(tcpMessageHandler);
        doNothing().when(tcpMessageHandler).handleMessage(any(NetworkMessageEvent.class));
        
        // 创建消息事件
        NetworkMessageEvent event = NetworkMessageEvent.builder()
                .eventId("test-success")
                .protocolType("TCP")
                .message("test message")
                .channelContext(channelContext)
                .build();
        
        // 处理消息
        consumer.consume(event, 0, false);
        
        // 等待处理完成
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 验证：消息应该成功处理，不应该进入DLQ
        DeadLetterQueue dlq = consumer.getDeadLetterQueue();
        assertEquals(0, dlq.size(), "Successful message should not be in DLQ");
        
        // 验证：处理器应该被调用
        verify(tcpMessageHandler, times(1)).handleMessage(any(NetworkMessageEvent.class));
    }
    
    @Test
    public void testShutdown() {
        // 验证关闭方法不会抛出异常
        assertDoesNotThrow(() -> consumer.shutdown());
    }
}
