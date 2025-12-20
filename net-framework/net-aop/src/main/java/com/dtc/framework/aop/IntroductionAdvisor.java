package com.dtc.framework.aop;

/**
 * 引入增强器接口
 * 用于实现接口引入功能（Introduction）
 * 
 * Introduction 是 AOP 的一个重要概念，允许通过 AOP 建议为对象实现额外的接口。
 * 这通常用于实现 mixin 模式，使对象能够实现多重继承的效果。
 * 
 * 参考 Spring Framework 的 IntroductionAdvisor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface IntroductionAdvisor extends Advisor, IntroductionInfo {
    
    /**
     * 获取类过滤器
     * 确定哪些目标类应该应用此引入
     * 
     * 这代表切点的类部分。注意：引入不支持方法匹配。
     * 
     * @return 类过滤器
     */
    ClassFilter getClassFilter();
    
    /**
     * 验证引入的接口是否可以被引入建议实现
     * 在添加 IntroductionAdvisor 之前调用
     * 
     * @throws IllegalArgumentException 如果引入的接口无法被引入建议实现
     */
    void validateInterfaces() throws IllegalArgumentException;
}
