package com.dtc.framework.context.request;

import com.dtc.request.RequestAttributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 简单的请求属性实现
 * 使用 Map 存储请求和会话级别的属性
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class SimpleRequestAttributes implements RequestAttributes {
    
    private static final Logger log = LoggerFactory.getLogger(SimpleRequestAttributes.class);
    
    // Request scope 属性
    private final Map<String, Object> requestAttributes = new ConcurrentHashMap<>();
    
    // Session scope 属性（使用会话 ID 作为 key）
    private final String sessionId;
    private static final Map<String, Map<String, Object>> sessionStore = new ConcurrentHashMap<>();
    private static final Map<String, Object> sessionMutexStore = new ConcurrentHashMap<>();
    
    // 销毁回调
    private final Map<String, List<Runnable>> requestDestructionCallbacks = new HashMap<>();
    private static final Map<String, Map<String, List<Runnable>>> sessionDestructionCallbacks = new ConcurrentHashMap<>();
    
    public SimpleRequestAttributes() {
        this.sessionId = UUID.randomUUID().toString();
        sessionStore.put(sessionId, new ConcurrentHashMap<>());
        sessionMutexStore.put(sessionId, new Object());
    }
    
    public SimpleRequestAttributes(String sessionId) {
        this.sessionId = sessionId != null ? sessionId : UUID.randomUUID().toString();
        sessionStore.computeIfAbsent(this.sessionId, k -> new ConcurrentHashMap<>());
        sessionMutexStore.computeIfAbsent(this.sessionId, k -> new Object());
    }
    
    @Override
    public Object getAttribute(String name, int scope) {
        if (scope == SCOPE_REQUEST) {
            return requestAttributes.get(name);
        } else if (scope == SCOPE_SESSION) {
            Map<String, Object> sessionAttrs = sessionStore.get(sessionId);
            return sessionAttrs != null ? sessionAttrs.get(name) : null;
        }
        return null;
    }
    
    @Override
    public void setAttribute(String name, Object value, int scope) {
        if (scope == SCOPE_REQUEST) {
            requestAttributes.put(name, value);
        } else if (scope == SCOPE_SESSION) {
            Map<String, Object> sessionAttrs = sessionStore.computeIfAbsent(sessionId, k -> new ConcurrentHashMap<>());
            sessionAttrs.put(name, value);
        }
    }
    
    @Override
    public Object removeAttribute(String name, int scope) {
        if (scope == SCOPE_REQUEST) {
            return requestAttributes.remove(name);
        } else if (scope == SCOPE_SESSION) {
            Map<String, Object> sessionAttrs = sessionStore.get(sessionId);
            return sessionAttrs != null ? sessionAttrs.remove(name) : null;
        }
        return null;
    }
    
    @Override
    public String[] getAttributeNames(int scope) {
        if (scope == SCOPE_REQUEST) {
            return requestAttributes.keySet().toArray(new String[0]);
        } else if (scope == SCOPE_SESSION) {
            Map<String, Object> sessionAttrs = sessionStore.get(sessionId);
            return sessionAttrs != null ? sessionAttrs.keySet().toArray(new String[0]) : new String[0];
        }
        return new String[0];
    }
    
    @Override
    public void registerDestructionCallback(String name, Runnable callback, int scope) {
        if (scope == SCOPE_REQUEST) {
            requestDestructionCallbacks.computeIfAbsent(name, k -> new ArrayList<>()).add(callback);
        } else if (scope == SCOPE_SESSION) {
            sessionDestructionCallbacks.computeIfAbsent(sessionId, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(name, k -> new ArrayList<>()).add(callback);
        }
    }
    
    @Override
    public String getSessionId() {
        return sessionId;
    }
    
    @Override
    public Object getSessionMutex() {
        return sessionMutexStore.computeIfAbsent(sessionId, k -> new Object());
    }
    
    /**
     * 清理请求属性（请求结束时调用）
     */
    public void requestCompleted() {
        // 执行请求级别的销毁回调
        for (Map.Entry<String, List<Runnable>> entry : requestDestructionCallbacks.entrySet()) {
            for (Runnable callback : entry.getValue()) {
                try {
                    callback.run();
                } catch (Exception e) {
                    log.warn("Error executing destruction callback for request attribute: {}", entry.getKey(), e);
                }
            }
        }
        requestDestructionCallbacks.clear();
        requestAttributes.clear();
    }
    
    /**
     * 清理会话属性（会话结束时调用）
     */
    public void sessionCompleted() {
        // 执行会话级别的销毁回调
        Map<String, List<Runnable>> callbacks = sessionDestructionCallbacks.remove(sessionId);
        if (callbacks != null) {
            for (Map.Entry<String, List<Runnable>> entry : callbacks.entrySet()) {
                for (Runnable callback : entry.getValue()) {
                    try {
                        callback.run();
                    } catch (Exception e) {
                        log.warn("Error executing destruction callback for session attribute: {}", entry.getKey(), e);
                    }
                }
            }
        }
        
        sessionStore.remove(sessionId);
        sessionMutexStore.remove(sessionId);
    }
}
