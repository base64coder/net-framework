package com.dtc.core.messaging.handler;

import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * HttpMessageHandler 测试
 */
@DisplayName("HTTP消息处理器测试")
public class HttpMessageHandlerTest {

    @Mock
    @SuppressWarnings("unchecked")
    private HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>> mockDispatching;

    @Mock
    private ResponseEnvelopeSupport responseEnvelopeSupport;

    private HttpMessageHandler httpMessageHandler;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        httpMessageHandler = new HttpMessageHandler(mockDispatching, responseEnvelopeSupport);
    }

    @Test
    @DisplayName("测试创建HttpMessageHandler")
    void testCreateHandler() {
        assertNotNull(httpMessageHandler);
    }

    @Test
    @DisplayName("测试处理HTTP消息事件")
    void testHandleMessage() {
        NetworkMessageEvent event = NetworkMessageEvent.builder()
                .eventId("test-001")
                .protocolType("HTTP")
                .message("test message")
                .build();
        
        assertDoesNotThrow(() -> httpMessageHandler.handleMessage(event));
    }

    @Test
    @DisplayName("测试处理空消息事件")
    void testHandleNullMessage() {
        // 处理null消息会抛出NullPointerException，这是预期的
        assertThrows(NullPointerException.class, 
            () -> httpMessageHandler.handleMessage(null));
    }

    @Test
    @DisplayName("测试处理无效消息")
    void testHandleInvalidMessage() {
        NetworkMessageEvent event = new NetworkMessageEvent();
        
        assertDoesNotThrow(() -> httpMessageHandler.handleMessage(event));
    }
}

