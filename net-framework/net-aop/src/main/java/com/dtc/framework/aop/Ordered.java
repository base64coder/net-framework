package com.dtc.framework.aop;

/**
 * 优先级常量
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public interface Ordered {
    
    /**
     * 最高优先级
     */
    int HIGHEST_PRECEDENCE = Integer.MIN_VALUE;
    
    /**
     * 最低优先级
     */
    int LOWEST_PRECEDENCE = Integer.MAX_VALUE;
}
