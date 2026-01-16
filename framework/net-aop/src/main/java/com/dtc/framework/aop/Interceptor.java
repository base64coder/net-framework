package com.dtc.framework.aop;

import com.dtc.framework.aop.annotation.Order;
import jakarta.annotation.Priority;

/**
 * 拦截器基接口
 * 
 * 统一所有拦截器的接口，支持优先级和顺序控制
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public interface Interceptor extends Advice {
    
    /**
     * 获取拦截器优先级（数字越小，优先级越高）
     * 
     * 优先级顺序：
     * 1. @Order 注解（Spring 风格）
     * 2. @Priority 注解（JSR-250 风格）
     * 3. 默认值：LOWEST_PRECEDENCE
     * 
     * @return 优先级值
     */
    default int getOrder() {
        // 检查 @Order 注解
        Order order = this.getClass().getAnnotation(Order.class);
        if (order != null) {
            return order.value();
        }
        
        // 检查 @Priority 注解
        Priority priority = this.getClass().getAnnotation(Priority.class);
        if (priority != null) {
            return priority.value();
        }
        
        // 默认最低优先级
        return Ordered.LOWEST_PRECEDENCE;
    }
}
