package com.dtc.core.web.adapter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.ResponseEntity;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

/**
 * HttpServletResponse 到 ResponseEntity 的适配器
 * 捕获 HttpServletResponse 的写入操作，转换为 ResponseEntity
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ServletToHttpResponseExAdapter extends HttpServletResponseWrapper {
    
    private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    private final PrintWriter writer;
    private int statusCode = 200;
    private String statusMessage = "OK";
    private final Map<String, String> headers = new HashMap<>();
    private String contentType = "application/json";
    
    public ServletToHttpResponseExAdapter(@NotNull HttpServletResponse response) {
        super(response);
        this.writer = new PrintWriter(outputStream);
    }
    
    @Override
    public void setStatus(int sc) {
        this.statusCode = sc;
        super.setStatus(sc);
    }
    
    public void setStatus(int sc, String sm) {
        this.statusCode = sc;
        this.statusMessage = sm;
        // HttpServletResponseWrapper 没有 setStatus(int, String) 方法，只调用 setStatus(int)
        super.setStatus(sc);
    }
    
    @Override
    public void sendError(int sc) throws IOException {
        this.statusCode = sc;
        super.sendError(sc);
    }
    
    @Override
    public void sendError(int sc, String msg) throws IOException {
        this.statusCode = sc;
        this.statusMessage = msg;
        super.sendError(sc, msg);
    }
    
    @Override
    public void setHeader(String name, String value) {
        this.headers.put(name.toLowerCase(), value);
        super.setHeader(name, value);
    }
    
    @Override
    public void addHeader(String name, String value) {
        String existing = this.headers.get(name.toLowerCase());
        if (existing != null) {
            this.headers.put(name.toLowerCase(), existing + ", " + value);
        } else {
            this.headers.put(name.toLowerCase(), value);
        }
        super.addHeader(name, value);
    }
    
    @Override
    public void setContentType(String type) {
        this.contentType = type;
        super.setContentType(type);
    }
    
    @Override
    public ServletOutputStream getOutputStream() throws IOException {
        return new ServletOutputStream() {
            @Override
            public void write(int b) throws IOException {
                outputStream.write(b);
            }
            
            @Override
            public void write(byte[] b) throws IOException {
                outputStream.write(b);
            }
            
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                outputStream.write(b, off, len);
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
    
    /**
     * 转换为 ResponseEntity
     */
    @NotNull
    public ResponseEntity<String> toResponseEntity() {
        // 确保 writer 的内容被刷新到 outputStream
        writer.flush();
        
        String body = outputStream.toString();
        
        // 构建协议特定属性
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("statusCode", statusCode);
        protocolAttributes.put("statusMessage", statusMessage);
        
        return new ResponseEntity.Builder<String>()
            .protocol("HTTP")
            .statusCode(statusCode)
            .statusMessage(statusMessage)
            .businessCode(statusCode) // 默认使用 HTTP 状态码作为业务码
            .message(statusMessage) // 默认使用 HTTP 状态消息
            .headers(headers)
            .body(body)
            .contentType(contentType)
            .timestamp(System.currentTimeMillis())
            .protocolAttributes(protocolAttributes)
            .build();
    }
    
    /**
     * 转换为 ResponseEntity（保持向后兼容的方法名）
     * @deprecated 使用 {@link #toResponseEntity()} 替代
     */
    @Deprecated
    @NotNull
    public ResponseEntity<String> toHttpResponseEx() {
        return toResponseEntity();
    }
    
    /**
     * 获取状态码
     */
    public int getStatusCode() {
        return statusCode;
    }
    
    /**
     * 获取状态消息
     */
    @NotNull
    public String getStatusMessage() {
        return statusMessage;
    }
    
    /**
     * 获取响应体
     */
    @Nullable
    public String getBody() {
        writer.flush();
        return outputStream.toString();
    }
}
