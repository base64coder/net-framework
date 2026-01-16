package com.dtc.framework.beans.scope;

import jakarta.inject.Provider;

/**
 * Scope 接口
 * 参照 Google Guice 的 Scope 接口设计
 * 
 * Scope 定义了 Bean 实例的可见性级别。默认情况下，Bean 没有 Scope，
 * 每次注入时都会创建新实例。通过关联 Scope，可以让创建的实例被"记住"并可能在其他注入中重用。
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface Scope {
    
    /**
     * 将 Provider 包装为 Scope 化的 Provider
     * 
     * 返回的 Provider 从当前 Scope 中返回对象。如果对象在当前 Scope 中不存在，
     * Provider 可以使用给定的 unscoped Provider 来获取一个。
     * 
     * @param beanName Bean 名称
     * @param unscoped 当实例在当前 Scope 中不存在时，用于定位实例的 Provider
     * @return 一个新的 Provider，只有当请求的对象在当前 Scope 中不存在时才委托给给定的 unscoped Provider
     */
    <T> Provider<T> scope(String beanName, Provider<T> unscoped);
    
    /**
     * Scope 的简短但有用的描述
     * 
     * @return Scope 描述
     */
    @Override
    String toString();
}

