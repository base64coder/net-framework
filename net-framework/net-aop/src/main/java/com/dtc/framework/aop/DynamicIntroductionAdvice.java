package com.dtc.framework.aop;

/**
 * 动态引入建议接口
 * 
 * 用于检查引入的接口是否应该被实现。
 * 如果返回 true，则说明该接口应该被实现。
 * 
 * 参考 Spring Framework 的 DynamicIntroductionAdvice 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface DynamicIntroductionAdvice {
    
    /**
     * 检查是否应该实现指定的接口
     * 
     * @param intf 要检查的接口
     * @return 如果应该实现该接口，返回 true；否则返回 false
     */
    boolean implementsInterface(Class<?> intf);
}
