package com.dtc.net.servlet.bridge;

import java.io.PrintWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.ResponseEntity;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Servlet到ResponseEntity适配器测试
 */
// @ExtendWith(MockitoExtension.class) // 暂时注释掉，因为缺少 MockitoExtension 依赖
@DisplayName("Servlet到ResponseEntity适配器测试")
public class ServletToHttpResponseExAdapterTest {

    @Mock
    private HttpServletResponse mockResponse;

    private ServletToHttpResponseExAdapter adapter;

    @BeforeEach
    void setUp() throws Exception {
        MockitoAnnotations.openMocks(this); // 初始化 Mock 对象
        adapter = new ServletToHttpResponseExAdapter(mockResponse);
    }

    @Test
    @DisplayName("测试设置状态码")
    void testSetStatus() {
        adapter.setStatus(200);
        assertEquals(200, adapter.getStatusCode());
    }

    @Test
    @DisplayName("测试设置状态码和消息")
    void testSetStatusWithMessage() {
        adapter.setStatus(404, "Not Found");
        assertEquals(404, adapter.getStatusCode());
        assertEquals("Not Found", adapter.getStatusMessage());
    }

    @Test
    @DisplayName("测试发送错误")
    void testSendError() throws Exception {
        adapter.sendError(500);
        assertEquals(500, adapter.getStatusCode());
    }

    @Test
    @DisplayName("测试发送错误和消息")
    void testSendErrorWithMessage() throws Exception {
        adapter.sendError(500, "Internal Server Error");
        assertEquals(500, adapter.getStatusCode());
        assertEquals("Internal Server Error", adapter.getStatusMessage());
    }

    @Test
    @DisplayName("测试设置头部")
    void testSetHeader() {
        adapter.setHeader("Content-Type", "application/json");
        
        ResponseEntity<String> response = adapter.toResponseEntity();
        assertEquals("application/json", response.getHeaders().get("content-type"));
    }

    @Test
    @DisplayName("测试添加头部")
    void testAddHeader() {
        adapter.addHeader("X-Custom", "value1");
        adapter.addHeader("X-Custom", "value2");
        
        ResponseEntity<String> response = adapter.toResponseEntity();
        String headerValue = response.getHeaders().get("x-custom");
        assertNotNull(headerValue);
        assertTrue(headerValue.contains("value1"));
        assertTrue(headerValue.contains("value2"));
    }

    @Test
    @DisplayName("测试设置内容类型")
    void testSetContentType() {
        adapter.setContentType("text/html");
        
        ResponseEntity<String> response = adapter.toResponseEntity();
        assertEquals("text/html", response.getContentType());
    }

    @Test
    @DisplayName("测试写入响应体")
    void testWriteBody() throws Exception {
        PrintWriter writer = adapter.getWriter();
        writer.write("Hello World");
        writer.flush();
        
        ResponseEntity<String> response = adapter.toResponseEntity();
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("Hello World"));
    }

    @Test
    @DisplayName("测试转换为ResponseEntity")
    void testToResponseEntity() throws Exception {
        adapter.setStatus(200);
        adapter.setHeader("Content-Type", "application/json");
        adapter.getWriter().write("{\"message\":\"test\"}");
        adapter.getWriter().flush();
        
        ResponseEntity<String> response = adapter.toResponseEntity();
        
        assertNotNull(response);
        assertEquals(200, response.getStatusCode());
        assertEquals("application/json", response.getContentType());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("test"));
    }

    @Test
    @DisplayName("测试获取响应体")
    void testGetBody() throws Exception {
        adapter.getWriter().write("test body");
        adapter.getWriter().flush();
        
        String body = adapter.getBody();
        assertNotNull(body);
        assertEquals("test body", body);
    }

    @Test
    @DisplayName("测试空响应体")
    void testEmptyBody() {
        ResponseEntity<String> response = adapter.toResponseEntity();
        assertNotNull(response);
        // 空响应体可能为null或空字符串
    }
}
