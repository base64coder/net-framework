package com.dtc.net.servlet.bridge;

import java.io.BufferedReader;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.RequestEntity;

/**
 * RequestEntity到Servlet适配器测试
 */
@DisplayName("RequestEntity到Servlet适配器测试")
public class RequestEntityToServletAdapterTest {

    private RequestEntity<?> requestEntity;
    private RequestEntityToServletAdapter adapter;

    @BeforeEach
    void setUp() {
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        requestEntity = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .body("test body")
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        adapter = new RequestEntityToServletAdapter(requestEntity);
    }

    @Test
    @DisplayName("测试获取方法")
    void testGetMethod() {
        assertEquals("GET", adapter.getMethod());
    }

    @Test
    @DisplayName("测试获取请求URI")
    void testGetRequestURI() {
        assertEquals("/test", adapter.getRequestURI());
    }

    @Test
    @DisplayName("测试获取查询字符串")
    void testGetQueryString() {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("key1", "value1");
        queryParams.put("key2", "value2");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", queryParams);
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        String queryString = adapter.getQueryString();
        assertNotNull(queryString);
        assertTrue(queryString.contains("key1=value1"));
        assertTrue(queryString.contains("key2=value2"));
    }

    @Test
    @DisplayName("测试获取参数")
    void testGetParameter() {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("name", "test");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", queryParams);
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        assertEquals("test", adapter.getParameter("name"));
        assertNull(adapter.getParameter("nonexistent"));
    }

    @Test
    @DisplayName("测试获取参数值数组")
    void testGetParameterValues() {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("key", "value1");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", queryParams);
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        String[] values = adapter.getParameterValues("key");
        assertNotNull(values);
        assertEquals(1, values.length);
        assertEquals("value1", values[0]);
    }

    @Test
    @DisplayName("测试获取参数名枚举")
    void testGetParameterNames() {
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("key1", "value1");
        queryParams.put("key2", "value2");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", queryParams);
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        Enumeration<String> names = adapter.getParameterNames();
        assertNotNull(names);
        
        int count = 0;
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            assertTrue(name.equals("key1") || name.equals("key2"));
            count++;
        }
        assertEquals(2, count);
    }

    @Test
    @DisplayName("测试获取请求体")
    void testGetReader() throws Exception {
        BufferedReader reader = adapter.getReader();
        assertNotNull(reader);
        
        String line = reader.readLine();
        assertNotNull(line);
        assertEquals("test body", line);
    }

    @Test
    @DisplayName("测试获取头部")
    void testGetHeader() {
        Map<String, String> headers = new HashMap<>();
        headers.put("content-type", "application/json");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(headers)
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        assertEquals("application/json", adapter.getHeader("Content-Type"));
        assertNull(adapter.getHeader("Nonexistent"));
    }

    @Test
    @DisplayName("测试获取头部枚举")
    void testGetHeaderNames() {
        Map<String, String> headers = new HashMap<>();
        headers.put("header1", "value1");
        headers.put("header2", "value2");
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(headers)
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        RequestEntityToServletAdapter adapter = new RequestEntityToServletAdapter(request);
        
        Enumeration<String> headerNames = adapter.getHeaderNames();
        assertNotNull(headerNames);
        
        int count = 0;
        while (headerNames.hasMoreElements()) {
            headerNames.nextElement();
            count++;
        }
        assertEquals(2, count);
    }

    @Test
    @DisplayName("测试获取请求URL")
    void testGetRequestURL() {
        StringBuffer url = adapter.getRequestURL();
        assertNotNull(url);
        assertTrue(url.toString().contains("/test"));
    }
}
