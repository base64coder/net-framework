package com.dtc.framework.beans.scope;

import jakarta.inject.Provider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.context.request.RequestAttributes;
import com.dtc.framework.context.request.RequestContextHolder;

/**
 * Request Scope 实现
 * Bean 实例在 HTTP 请求范围内共享
 * 
 * 参考 Spring Framework 的 RequestScope 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class RequestScope implements Scope {
    
    private static final Logger log = LoggerFactory.getLogger(RequestScope.class);
    
    @Override
    public <T> Provider<T> scope(String beanName, Provider<T> unscoped) {
        return new RequestScopedProvider<>(beanName, unscoped);
    }
    
    @Override
    public String toString() {
        return "RequestScope";
    }
    
    /**
     * Request Scope 的 Provider 实现
     */
    private static class RequestScopedProvider<T> implements Provider<T> {
        private final String beanName;
        private final Provider<T> unscoped;
        
        public RequestScopedProvider(String beanName, Provider<T> unscoped) {
            this.beanName = beanName;
            this.unscoped = unscoped;
        }
        
        @Override
        public T get() {
            try {
                RequestAttributes attributes = RequestContextHolder.currentRequestAttributes();
                
                // 从 Request scope 获取 Bean
                @SuppressWarnings("unchecked")
                T bean = (T) attributes.getAttribute(beanName, RequestAttributes.SCOPE_REQUEST);
                
                if (bean == null) {
                    // Bean 不存在，创建新实例
                    bean = unscoped.get();
                    attributes.setAttribute(beanName, bean, RequestAttributes.SCOPE_REQUEST);
                }
                
                return bean;
            } catch (IllegalStateException e) {
                // 不在请求上下文中，直接返回新实例
                log.debug("No request context available, creating unscoped instance for bean: {}", beanName);
                return unscoped.get();
            }
        }
    }
}
