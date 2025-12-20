package com.dtc.core.web.adapter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.RequestEntity;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * RequestEntity 到 HttpServletRequest 的适配器
 * 将通用的 RequestEntity 适配为标准的 HttpServletRequest，以便 DispatcherServlet 可以处理
 * 
 * 直接实现 HttpServletRequest 接口，而不是继承 HttpServletRequestWrapper，
 * 因为我们是从 RequestEntity 转换，而不是包装一个现有的 HttpServletRequest。
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class HttpRequestExToServletAdapter implements HttpServletRequest {
    
    private final RequestEntity<?> requestEntity;
    private final Map<String, String[]> parameterMap;
    private final BufferedReader reader;
    
    public HttpRequestExToServletAdapter(@NotNull RequestEntity<?> requestEntity) {
        this.requestEntity = requestEntity;
        this.parameterMap = buildParameterMap();
        this.reader = createReader();
    }
    
    @Override
    public String getMethod() {
        Object method = requestEntity.getProtocolAttribute("method");
        return method instanceof String ? (String) method : "GET";
    }
    
    @Override
    public String getRequestURI() {
        return requestEntity.getPath();
    }
    
    @Override
    public StringBuffer getRequestURL() {
        StringBuffer url = new StringBuffer();
        String scheme = getScheme();
        String serverName = getServerName();
        int serverPort = getServerPort();
        String contextPath = getContextPath();
        String servletPath = getServletPath();
        String pathInfo = getPathInfo();
        String queryString = getQueryString();
        
        url.append(scheme).append("://").append(serverName);
        if (serverPort > 0 && ((scheme.equals("http") && serverPort != 80) || 
                                (scheme.equals("https") && serverPort != 443))) {
            url.append(':').append(serverPort);
        }
        url.append(contextPath).append(servletPath);
        if (pathInfo != null) {
            url.append(pathInfo);
        }
        if (queryString != null) {
            url.append('?').append(queryString);
        }
        return url;
    }
    
    @Override
    public String getQueryString() {
        @SuppressWarnings("unchecked")
        Map<String, String> queryParams = (Map<String, String>) requestEntity.getProtocolAttribute("queryParameters");
        if (queryParams == null || queryParams.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : queryParams.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }
    
    @Override
    public String getParameter(String name) {
        String[] values = getParameterValues(name);
        return values != null && values.length > 0 ? values[0] : null;
    }
    
    @Override
    public Enumeration<String> getParameterNames() {
        return Collections.enumeration(parameterMap.keySet());
    }
    
    @Override
    public String[] getParameterValues(String name) {
        return parameterMap.get(name);
    }
    
    @Override
    public Map<String, String[]> getParameterMap() {
        return Collections.unmodifiableMap(parameterMap);
    }
    
    @Override
    public String getHeader(String name) {
        return requestEntity.getHeaders().get(name.toLowerCase());
    }
    
    @Override
    public Enumeration<String> getHeaders(String name) {
        String value = getHeader(name);
        if (value == null) {
            return Collections.emptyEnumeration();
        }
        return Collections.enumeration(Collections.singletonList(value));
    }
    
    @Override
    public Enumeration<String> getHeaderNames() {
        return Collections.enumeration(requestEntity.getHeaders().keySet());
    }
    
    @Override
    public int getIntHeader(String name) {
        String value = getHeader(name);
        if (value == null) {
            return -1;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
    
    @Override
    public long getDateHeader(String name) {
        String value = getHeader(name);
        if (value == null) {
            return -1;
        }
        // 简化实现，实际应该解析日期
        return -1;
    }
    
    @Override
    public String getContentType() {
        return requestEntity.getContentType();
    }
    
    @Override
    public int getContentLength() {
        String body = requestEntity.getBodyAsString();
        return body != null ? body.getBytes().length : -1;
    }
    
    @Override
    public long getContentLengthLong() {
        return getContentLength();
    }
    
    @Override
    public String getCharacterEncoding() {
        String contentType = getContentType();
        if (contentType != null) {
            int charsetIndex = contentType.indexOf("charset=");
            if (charsetIndex >= 0) {
                return contentType.substring(charsetIndex + 8).trim();
            }
        }
        return "UTF-8";
    }
    
    @Override
    public void setCharacterEncoding(String env) throws UnsupportedEncodingException {
        // 只读适配器，不支持设置字符编码
    }
    
    @Override
    public BufferedReader getReader() throws UnsupportedEncodingException {
        return reader;
    }
    
    @Override
    public jakarta.servlet.ServletInputStream getInputStream() {
        String body = requestEntity.getBodyAsString();
        if (body == null) {
            body = "";
        }
        final ByteArrayInputStream inputStream = new ByteArrayInputStream(body.getBytes());
        return new jakarta.servlet.ServletInputStream() {
            @Override
            public int read() throws IOException {
                return inputStream.read();
            }
            
            @Override
            public boolean isFinished() {
                return inputStream.available() == 0;
            }
            
            @Override
            public boolean isReady() {
                return true;
            }
            
            @Override
            public void setReadListener(jakarta.servlet.ReadListener listener) {
                // 不支持异步读取
            }
        };
    }
    
    @Override
    public String getRemoteAddr() {
        return "127.0.0.1"; // 默认值，可以从 RequestEntity 的 protocolAttributes 扩展
    }
    
    @Override
    public String getRemoteHost() {
        return getRemoteAddr();
    }
    
    @Override
    public int getRemotePort() {
        return 0; // 默认值
    }
    
    @Override
    public String getLocalAddr() {
        return "127.0.0.1";
    }
    
    @Override
    public String getLocalName() {
        return "localhost";
    }
    
    @Override
    public int getLocalPort() {
        return 8080; // 默认值
    }
    
    @Override
    public String getServerName() {
        String host = requestEntity.getHeader("Host");
        if (host != null) {
            int colonIndex = host.indexOf(':');
            return colonIndex >= 0 ? host.substring(0, colonIndex) : host;
        }
        return "localhost";
    }
    
    @Override
    public int getServerPort() {
        String host = requestEntity.getHeader("Host");
        if (host != null) {
            int colonIndex = host.indexOf(':');
            if (colonIndex >= 0) {
                try {
                    return Integer.parseInt(host.substring(colonIndex + 1));
                } catch (NumberFormatException e) {
                    // 忽略
                }
            }
        }
        return 8080;
    }
    
    @Override
    public String getScheme() {
        return "http"; // 默认值，可以从 RequestEntity 的 protocolAttributes 扩展
    }
    
    @Override
    public String getProtocol() {
        Object version = requestEntity.getProtocolAttribute("version");
        return version != null ? version.toString() : "HTTP/1.1";
    }
    
    @Override
    public String getContextPath() {
        return "";
    }
    
    @Override
    public String getServletPath() {
        return "";
    }
    
    @Override
    public String getPathInfo() {
        return requestEntity.getPath();
    }
    
    @Override
    public String getPathTranslated() {
        return null;
    }
    
    @Override
    public Principal getUserPrincipal() {
        return null;
    }
    
    @Override
    public boolean isUserInRole(String role) {
        return false;
    }
    
    @Override
    public boolean isSecure() {
        return "https".equals(getScheme());
    }
    
    @Override
    public String getAuthType() {
        return null;
    }
    
    @Override
    public String getRemoteUser() {
        return null;
    }
    
    @Override
    public Cookie[] getCookies() {
        String cookieHeader = getHeader("Cookie");
        if (cookieHeader == null || cookieHeader.isEmpty()) {
            return null;
        }
        // 简化实现，实际应该解析 Cookie
        return new Cookie[0];
    }
    
    @Override
    public java.util.Locale getLocale() {
        String acceptLanguage = getHeader("Accept-Language");
        if (acceptLanguage != null && !acceptLanguage.isEmpty()) {
            // 简化实现，实际应该解析 Accept-Language
            return java.util.Locale.getDefault();
        }
        return java.util.Locale.getDefault();
    }
    
    @Override
    public Enumeration<java.util.Locale> getLocales() {
        return Collections.enumeration(Collections.singletonList(getLocale()));
    }
    
    @Override
    public Object getAttribute(String name) {
        // 支持路径变量等属性
        if (HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE.equals(name)) {
            @SuppressWarnings("unchecked")
            Map<String, String> pathParameters = (Map<String, String>) requestEntity.getProtocolAttribute("pathParameters");
            return pathParameters != null ? pathParameters : Collections.emptyMap();
        }
        return null;
    }
    
    @Override
    public Enumeration<String> getAttributeNames() {
        List<String> names = new ArrayList<>();
        @SuppressWarnings("unchecked")
        Map<String, String> pathParameters = (Map<String, String>) requestEntity.getProtocolAttribute("pathParameters");
        if (pathParameters != null && !pathParameters.isEmpty()) {
            names.add(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        }
        return Collections.enumeration(names);
    }
    
    @Override
    public void setAttribute(String name, Object o) {
        // 只读适配器，不支持设置属性
    }
    
    @Override
    public void removeAttribute(String name) {
        // 只读适配器，不支持移除属性
    }
    
    @Override
    public jakarta.servlet.RequestDispatcher getRequestDispatcher(String path) {
        return null; // 不支持请求转发
    }
    
    @Override
    public jakarta.servlet.AsyncContext getAsyncContext() {
        return null; // 不支持异步
    }
    
    @Override
    public boolean isAsyncStarted() {
        return false;
    }
    
    @Override
    public boolean isAsyncSupported() {
        return false;
    }
    
    @Override
    public jakarta.servlet.AsyncContext startAsync() throws IllegalStateException {
        throw new IllegalStateException("Async not supported");
    }
    
    @Override
    public jakarta.servlet.AsyncContext startAsync(jakarta.servlet.ServletRequest servletRequest, jakarta.servlet.ServletResponse servletResponse) throws IllegalStateException {
        throw new IllegalStateException("Async not supported");
    }
    
    @Override
    public jakarta.servlet.http.HttpSession getSession() {
        return null; // 不支持 Session
    }
    
    @Override
    public jakarta.servlet.http.HttpSession getSession(boolean create) {
        return null; // 不支持 Session
    }
    
    @Override
    public String changeSessionId() {
        throw new UnsupportedOperationException("Session not supported");
    }
    
    @Override
    public jakarta.servlet.ServletContext getServletContext() {
        return null; // 不支持 ServletContext
    }
    
    @Override
    public jakarta.servlet.DispatcherType getDispatcherType() {
        return jakarta.servlet.DispatcherType.REQUEST;
    }
    
    @Override
    public String getRequestedSessionId() {
        return null;
    }
    
    @Override
    public boolean isRequestedSessionIdValid() {
        return false;
    }
    
    @Override
    public boolean isRequestedSessionIdFromCookie() {
        return false;
    }
    
    @Override
    public boolean isRequestedSessionIdFromURL() {
        return false;
    }
    
    @Deprecated
    public boolean isRequestedSessionIdFromUrl() {
        return isRequestedSessionIdFromURL();
    }
    
    @Override
    public boolean authenticate(jakarta.servlet.http.HttpServletResponse response) throws IOException, jakarta.servlet.ServletException {
        return false;
    }
    
    @Override
    public void login(String username, String password) throws jakarta.servlet.ServletException {
        throw new UnsupportedOperationException("Login not supported");
    }
    
    @Override
    public void logout() throws jakarta.servlet.ServletException {
        throw new UnsupportedOperationException("Logout not supported");
    }
    
    @Override
    public java.util.Collection<jakarta.servlet.http.Part> getParts() throws IOException, jakarta.servlet.ServletException {
        return Collections.emptyList();
    }
    
    @Override
    public jakarta.servlet.http.Part getPart(String name) throws IOException, jakarta.servlet.ServletException {
        return null;
    }
    
    @Override
    public <T extends jakarta.servlet.http.HttpUpgradeHandler> T upgrade(Class<T> httpUpgradeHandlerClass) throws IOException, jakarta.servlet.ServletException {
        return null;
    }
    
    @Override
    public String getProtocolRequestId() {
        return null;
    }
    
    @Override
    public String getRequestId() {
        return null;
    }
    
    @Override
    public jakarta.servlet.ServletConnection getServletConnection() {
        return new jakarta.servlet.ServletConnection() {
            @Override
            public String getProtocol() {
                return HttpRequestExToServletAdapter.this.getProtocol();
            }
            
            @Override
            public String getProtocolConnectionId() {
                return null;
            }
            
            @Override
            public String getConnectionId() {
                return null;
            }
            
            @Override
            public boolean isSecure() {
                return HttpRequestExToServletAdapter.this.isSecure();
            }
        };
    }
    
    /**
     * 构建参数映射
     */
    private Map<String, String[]> buildParameterMap() {
        Map<String, String[]> map = new HashMap<>();
        
        // 添加查询参数
        @SuppressWarnings("unchecked")
        Map<String, String> queryParameters = (Map<String, String>) requestEntity.getProtocolAttribute("queryParameters");
        if (queryParameters != null) {
            for (Map.Entry<String, String> entry : queryParameters.entrySet()) {
                map.put(entry.getKey(), new String[]{entry.getValue()});
            }
        }
        
        // 添加路径参数
        @SuppressWarnings("unchecked")
        Map<String, String> pathParameters = (Map<String, String>) requestEntity.getProtocolAttribute("pathParameters");
        if (pathParameters != null) {
            for (Map.Entry<String, String> entry : pathParameters.entrySet()) {
                map.put(entry.getKey(), new String[]{entry.getValue()});
            }
        }
        
        return map;
    }
    
    /**
     * 创建 BufferedReader
     */
    private BufferedReader createReader() {
        String body = requestEntity.getBodyAsString();
        if (body == null) {
            body = "";
        }
        try {
            return new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(body.getBytes(getCharacterEncoding())), 
                getCharacterEncoding()));
        } catch (UnsupportedEncodingException e) {
            return new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(body.getBytes())));
        }
    }
    
    /**
     * HandlerMapping 常量（避免循环依赖）
     */
    private static class HandlerMapping {
        static final String URI_TEMPLATE_VARIABLES_ATTRIBUTE = "com.dtc.framework.web.servlet.HandlerMapping.uriTemplateVariables";
    }
}
