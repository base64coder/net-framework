package com.dtc.framework.beans.annotation;

/**
 * Scope 代理模式枚举
 * 
 * 参考 Spring Framework 的 ScopedProxyMode 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public enum ScopedProxyMode {
    
    /**
     * 不使用代理（默认）
     */
    NO,
    
    /**
     * 使用 JDK 动态代理（仅适用于接口）
     */
    INTERFACES,
    
    /**
     * 使用 CGLIB/ByteBuddy 代理（适用于类和接口）
     */
    TARGET_CLASS
}
