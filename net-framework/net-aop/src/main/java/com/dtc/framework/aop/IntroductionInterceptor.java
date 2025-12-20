package com.dtc.framework.aop;

/**
 * 引入拦截器接口
 * 
 * 这是 MethodInterceptor 的子接口，允许拦截器实现额外的接口，
 * 并通过使用该拦截器的代理使这些接口可用。这是 AOP 的一个基本概念，称为引入（Introduction）。
 * 
 * 引入通常用于实现 mixin 模式，使对象能够实现多重继承的效果。
 * 
 * 参考 Spring Framework 的 IntroductionInterceptor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface IntroductionInterceptor extends MethodInterceptor, DynamicIntroductionAdvice {
    
    // 继承自 MethodInterceptor 和 DynamicIntroductionAdvice
    // 不需要额外的方法
}
