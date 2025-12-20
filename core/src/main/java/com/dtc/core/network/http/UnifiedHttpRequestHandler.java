package com.dtc.core.network.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.adapter.HttpRequestExToServletAdapter;
import com.dtc.core.web.adapter.ServletToHttpResponseExAdapter;
import com.dtc.framework.context.ApplicationContext;
import com.dtc.framework.web.servlet.DispatcherServlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 统一的 HTTP 请求处理器
 * 整合注解驱动（net-web）和插件模式（core）两种处理方式
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class UnifiedHttpRequestHandler {
    
    private static final Logger log = LoggerFactory.getLogger(UnifiedHttpRequestHandler.class);
    
    private final HttpRequestHandler coreHandler;
    private final DispatcherServlet servletDispatcher;
    private final ApplicationContext applicationContext;
    private final AtomicBoolean servletDispatcherInitialized = new AtomicBoolean(false);
    
    public UnifiedHttpRequestHandler(@NotNull HttpRequestHandler coreHandler,
                                    @Nullable DispatcherServlet servletDispatcher,
                                    @NotNull ApplicationContext applicationContext) {
        this.coreHandler = coreHandler;
        this.servletDispatcher = servletDispatcher;
        this.applicationContext = applicationContext;
    }
    
    /**
     * 处理 HTTP 请求
     * 优先使用 DispatcherServlet（注解驱动），如果未找到处理器，则使用路由管理器（插件模式）
     * 
     * @param request HTTP 请求实体
     * @return HTTP 响应实体
     */
    @NotNull
    public ResponseEntity<String> handleRequest(@NotNull RequestEntity<?> request) {
        // 如果 DispatcherServlet 可用，先尝试使用它处理
        if (servletDispatcher != null) {
            try {
                initializeServletDispatcherIfNeeded();
                
                // 将 RequestEntity 适配为 HttpServletRequest
                HttpRequestExToServletAdapter servletRequest = new HttpRequestExToServletAdapter(request);
                
                // 创建响应适配器
                HttpServletResponse servletResponse = createMockHttpServletResponse();
                ServletToHttpResponseExAdapter responseAdapter = new ServletToHttpResponseExAdapter(servletResponse);
                
                // 使用 DispatcherServlet 处理请求
                servletDispatcher.service(servletRequest, responseAdapter);
                
                // 检查是否成功处理（状态码不是 404）
                ResponseEntity<String> response = responseAdapter.toResponseEntity();
                if (response.getStatusCode() != 404) {
                    Object method = request.getProtocolAttribute("method");
                    String methodStr = method instanceof String ? (String) method : "UNKNOWN";
                    log.debug("Request handled by DispatcherServlet: {} {} -> {}", 
                        methodStr, request.getPath(), response.getStatusCode());
                    return response;
                }
                
                // 如果返回 404，继续使用路由管理器
                Object method = request.getProtocolAttribute("method");
                String methodStr = method instanceof String ? (String) method : "UNKNOWN";
                log.debug("DispatcherServlet returned 404, trying route manager: {} {}", 
                    methodStr, request.getPath());
                
            } catch (Exception e) {
                log.warn("Error processing request with DispatcherServlet, falling back to route manager: {}", 
                    e.getMessage());
            }
        }
        
        // 使用 core 模块的路由管理器处理
        return coreHandler.handleRequest(request);
    }
    
    /**
     * 初始化 DispatcherServlet（如果需要）
     */
    private void initializeServletDispatcherIfNeeded() {
        if (!servletDispatcherInitialized.get()) {
            synchronized (this) {
                if (!servletDispatcherInitialized.get()) {
                    try {
                        servletDispatcher.init();
                        servletDispatcherInitialized.set(true);
                        log.info("DispatcherServlet initialized successfully");
                    } catch (ServletException e) {
                        log.error("Failed to initialize DispatcherServlet", e);
                    }
                }
            }
        }
    }
    
    /**
     * 创建模拟的 HttpServletResponse
     * 注意：这是一个简化实现，实际应该创建一个完整的响应对象
     */
    @NotNull
    private HttpServletResponse createMockHttpServletResponse() {
        // 这里需要创建一个 HttpServletResponse 的实现
        // 为了简化，我们使用一个包装类
        return new jakarta.servlet.http.HttpServletResponse() {
            private int status = 200;
            private String statusMessage = "OK";
            private final Map<String, String> headers = new java.util.HashMap<>();
            private String contentType = "application/json";
            private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            private PrintWriter writer = new PrintWriter(outputStream);
            
            @Override
            public void setStatus(int sc) {
                this.status = sc;
            }
            
            // 注意：HttpServletResponse 接口中没有 setStatus(int, String) 方法
            // 这个方法在 Servlet API 2.5 中已废弃，但为了兼容性保留
            
            @Override
            public int getStatus() {
                return status;
            }
            
            @Override
            public void setHeader(String name, String value) {
                headers.put(name.toLowerCase(), value);
            }
            
            @Override
            public void addHeader(String name, String value) {
                String existing = headers.get(name.toLowerCase());
                if (existing != null) {
                    headers.put(name.toLowerCase(), existing + ", " + value);
                } else {
                    headers.put(name.toLowerCase(), value);
                }
            }
            
            @Override
            public void setContentType(String type) {
                this.contentType = type;
            }
            
            @Override
            public String getContentType() {
                return contentType;
            }
            
            @Override
            public void setContentLength(int len) {}
            
            @Override
            public void setContentLengthLong(long len) {}
            
            @Override
            public ServletOutputStream getOutputStream() throws IOException {
                return new jakarta.servlet.ServletOutputStream() {
                    @Override
                    public void write(int b) throws IOException {
                        outputStream.write(b);
                    }
                    
                    @Override
                    public boolean isReady() {
                        return true;
                    }
                    
                    @Override
                    public void setWriteListener(jakarta.servlet.WriteListener listener) {
                        // 不支持异步写入
                    }
                };
            }
            
            @Override
            public PrintWriter getWriter() throws IOException {
                return writer;
            }
            
            // 实现其他必需的方法...
            @Override public void addCookie(jakarta.servlet.http.Cookie cookie) {}
            @Override public boolean containsHeader(String name) { return headers.containsKey(name.toLowerCase()); }
            @Override public String encodeURL(String url) { return url; }
            @Override public String encodeRedirectURL(String url) { return url; }
            public String encodeUrl(String url) { return url; }
            public String encodeRedirectUrl(String url) { return url; }
            @Override public void sendError(int sc, String msg) throws IOException { this.status = sc; this.statusMessage = msg; }
            @Override public void sendError(int sc) throws IOException { this.status = sc; }
            @Override public void sendRedirect(String location) throws IOException { this.status = 302; setHeader("Location", location); }
            @Override public void setDateHeader(String name, long date) { setHeader(name, String.valueOf(date)); }
            @Override public void addDateHeader(String name, long date) { addHeader(name, String.valueOf(date)); }
            @Override public void setIntHeader(String name, int value) { setHeader(name, String.valueOf(value)); }
            @Override public void addIntHeader(String name, int value) { addHeader(name, String.valueOf(value)); }
            @Override public void setCharacterEncoding(String charset) {}
            @Override public String getCharacterEncoding() { return "UTF-8"; }
            @Override public void flushBuffer() throws IOException {}
            @Override public int getBufferSize() { return 8192; }
            @Override public void setBufferSize(int size) {}
            @Override public void reset() {}
            @Override public void resetBuffer() {}
            @Override public boolean isCommitted() { return false; }
            @Override public void setLocale(java.util.Locale loc) {}
            @Override public java.util.Locale getLocale() { return java.util.Locale.getDefault(); }
            @Override public java.util.Collection<String> getHeaderNames() { return headers.keySet(); }
            @Override public String getHeader(String name) { return headers.get(name.toLowerCase()); }
            @Override public java.util.Collection<String> getHeaders(String name) { 
                String value = headers.get(name.toLowerCase());
                return value != null ? java.util.Collections.singletonList(value) : java.util.Collections.emptyList();
            }
        };
    }
    
    /**
     * 检查 DispatcherServlet 是否可用
     */
    public boolean isServletDispatcherAvailable() {
        return servletDispatcher != null;
    }
}
