package com.dtc.net.servlet.bridge;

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
 * <p><b>为什么需要这个适配器？</b></p>
 * <ul>
 *   <li><b>协议无关性</b>：框架设计为支持多协议（HTTP、TCP、UDP、WebSocket、MQTT），
 *       内部统一使用 {@link RequestEntity} 作为请求模型，保持框架一致性</li>
 *   <li><b>集成需求</b>：当需要与 Spring 风格的 {@link DispatcherServlet} 集成时，
 *       DispatcherServlet 要求 {@link HttpServletRequest} 接口，所以需要适配层</li>
 *   <li><b>解耦设计</b>：核心框架不直接依赖 Servlet API，只在需要时才进行适配</li>
 * </ul>
 * 
 * <p><b>为什么不直接使用 HttpServletRequest？</b></p>
 * <ul>
 *   <li>如果直接使用 {@link HttpServletRequest}，框架将只能支持 HTTP 协议</li>
 *   <li>无法支持 TCP、UDP、WebSocket、MQTT 等其他协议</li>
 *   <li>框架内部模型不统一（部分用 RequestEntity，部分用 HttpServletRequest）</li>
 *   <li>未来扩展新协议时需要大量重构</li>
 * </ul>
 * 
 * <p><b>使用场景</b></p>
 * <ul>
 *   <li>纯 HTTP 处理：直接使用 {@link RequestEntity}，不需要此适配器</li>
 *   <li>DispatcherServlet 集成：需要此适配器将 {@link RequestEntity} 转换为 {@link HttpServletRequest}</li>
 * </ul>
 * 
 * <p>直接实现 {@link HttpServletRequest} 接口，而不是继承 {@link jakarta.servlet.http.HttpServletRequestWrapper}，
 * 因为我们是从 {@link RequestEntity} 转换，而不是包装一个现有的 {@link HttpServletRequest}。
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 * @see RequestEntity
 * @see com.dtc.net.http.mvc.ServletMvcUnifiedHttpRequestDispatching
 */
public class RequestEntityToServletAdapter implements HttpServletRequest {
    
    private final RequestEntity<?> requestEntity;
    private final Map<String, String[]> parameterMap;
    private final BufferedReader reader;
    
    public RequestEntityToServletAdapter(@NotNull RequestEntity<?> requestEntity) {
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
        return requestEntity.getHeader(name);
    }
    
    @Override
    public Enumeration<String> getHeaders(String name) {
        String value = requestEntity.getHeader(name);
        if (value != null) {
            List<String> values = new ArrayList<>();
            values.add(value);
            return Collections.enumeration(values);
        }
        return Collections.emptyEnumeration();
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
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1;
        }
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
        if (contentType != null && contentType.contains("charset=")) {
            int index = contentType.indexOf("charset=");
            String encoding = contentType.substring(index + 8).trim();
            if (encoding.contains(";")) {
                encoding = encoding.substring(0, encoding.indexOf(";")).trim();
            }
            return encoding;
        }
        return "UTF-8";
    }
    
    @Override
    public void setCharacterEncoding(String env) throws UnsupportedEncodingException {
        // RequestEntity 是只读的，无法设置字符编码
    }
    
    @Override
    public BufferedReader getReader() throws IOException {
        return reader;
    }
    
    @Override
    public String getRemoteAddr() {
        // 从协议属性中获取远程地址
        Object remoteAddr = requestEntity.getProtocolAttribute("remoteAddr");
        return remoteAddr != null ? remoteAddr.toString() : "unknown";
    }
    
    @Override
    public String getRemoteHost() {
        return getRemoteAddr();
    }
    
    @Override
    public int getRemotePort() {
        Object remotePort = requestEntity.getProtocolAttribute("remotePort");
        if (remotePort instanceof Number) {
            return ((Number) remotePort).intValue();
        }
        return -1;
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
        Object localPort = requestEntity.getProtocolAttribute("localPort");
        if (localPort instanceof Number) {
            return ((Number) localPort).intValue();
        }
        return -1;
    }
    
    @Override
    public String getProtocol() {
        Object version = requestEntity.getProtocolAttribute("version");
        if (version != null) {
            return version.toString();
        }
        return "HTTP/1.1";
    }
    
    @Override
    public String getScheme() {
        return "http";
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
        return getPathInfo();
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
    public Cookie[] getCookies() {
        String cookieHeader = getHeader("Cookie");
        if (cookieHeader == null || cookieHeader.isEmpty()) {
            return null;
        }
        
        List<Cookie> cookies = new ArrayList<>();
        String[] cookiePairs = cookieHeader.split(";");
        for (String pair : cookiePairs) {
            String[] keyValue = pair.trim().split("=", 2);
            if (keyValue.length == 2) {
                Cookie cookie = new Cookie(keyValue[0].trim(), keyValue[1].trim());
                cookies.add(cookie);
            }
        }
        return cookies.toArray(new Cookie[0]);
    }
    
    @Override
    public jakarta.servlet.ServletInputStream getInputStream() throws IOException {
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
    public String getRequestedSessionId() {
        return null;
    }
    
    @Override
    public jakarta.servlet.http.HttpSession getSession() {
        return null;
    }
    
    @Override
    public jakarta.servlet.http.HttpSession getSession(boolean create) {
        return null;
    }
    
    @Override
    public String changeSessionId() {
        throw new UnsupportedOperationException("Session not supported");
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
    public String getRemoteUser() {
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
    public java.util.Locale getLocale() {
        String acceptLanguage = getHeader("Accept-Language");
        if (acceptLanguage != null && !acceptLanguage.isEmpty()) {
            String[] parts = acceptLanguage.split(",");
            if (parts.length > 0) {
                String localeStr = parts[0].trim().split(";")[0];
                String[] localeParts = localeStr.split("-");
                if (localeParts.length == 2) {
                    return java.util.Locale.forLanguageTag(localeStr);
                } else if (localeParts.length == 1) {
                    return java.util.Locale.forLanguageTag(localeParts[0]);
                }
            }
        }
        return java.util.Locale.getDefault();
    }
    
    @Override
    public Enumeration<java.util.Locale> getLocales() {
        return Collections.enumeration(Collections.singletonList(getLocale()));
    }
    
    @Override
    public jakarta.servlet.RequestDispatcher getRequestDispatcher(String path) {
        return null;
    }
    
    
    @Override
    public jakarta.servlet.ServletContext getServletContext() {
        return null;
    }
    
    @Override
    public jakarta.servlet.AsyncContext startAsync() throws IllegalStateException {
        throw new IllegalStateException("Async not supported");
    }
    
    @Override
    public jakarta.servlet.AsyncContext startAsync(jakarta.servlet.ServletRequest servletRequest, 
                                                   jakarta.servlet.ServletResponse servletResponse) throws IllegalStateException {
        throw new IllegalStateException("Async not supported");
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
    public jakarta.servlet.AsyncContext getAsyncContext() {
        return null;
    }
    
    @Override
    public jakarta.servlet.DispatcherType getDispatcherType() {
        return jakarta.servlet.DispatcherType.REQUEST;
    }
    
    @Override
    public jakarta.servlet.ServletConnection getServletConnection() {
        return new jakarta.servlet.ServletConnection() {
            @Override
            public String getProtocol() {
                return RequestEntityToServletAdapter.this.getProtocol();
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
                return RequestEntityToServletAdapter.this.isSecure();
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
