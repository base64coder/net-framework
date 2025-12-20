package com.dtc.framework.context.request;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 请求上下文持有者
 * 使用 ThreadLocal 存储当前线程的请求属性
 * 
 * 参考 Spring Framework 的 RequestContextHolder 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public abstract class RequestContextHolder {
    
    private static final Logger log = LoggerFactory.getLogger(RequestContextHolder.class);
    
    private static final ThreadLocal<RequestAttributes> requestAttributesHolder = 
        new ThreadLocal<>();
    
    /**
     * 重置当前线程的请求属性
     */
    public static void resetRequestAttributes() {
        requestAttributesHolder.remove();
    }
    
    /**
     * 绑定请求属性到当前线程
     * 
     * @param attributes 请求属性，或 null 表示重置
     */
    public static void setRequestAttributes(RequestAttributes attributes) {
        if (attributes == null) {
            resetRequestAttributes();
        } else {
            requestAttributesHolder.set(attributes);
        }
    }
    
    /**
     * 获取当前线程的请求属性
     * 
     * @return 请求属性，如果不存在则返回 null
     */
    public static RequestAttributes getRequestAttributes() {
        return requestAttributesHolder.get();
    }
    
    /**
     * 获取当前线程的请求属性（必须存在）
     * 
     * @return 请求属性
     * @throws IllegalStateException 如果请求属性不存在
     */
    public static RequestAttributes currentRequestAttributes() throws IllegalStateException {
        RequestAttributes attributes = getRequestAttributes();
        if (attributes == null) {
            throw new IllegalStateException(
                "No thread-bound request found: " +
                "Are you referring to request attributes outside of an actual web request? " +
                "If you are actually operating within a web request and still receive this message, " +
                "your code is probably running outside of a request context. " +
                "In this case, use RequestContextFilter or similar to expose the current request.");
        }
        return attributes;
    }
}
