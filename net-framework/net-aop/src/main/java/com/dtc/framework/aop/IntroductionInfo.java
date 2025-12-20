package com.dtc.framework.aop;

/**
 * 引入信息接口
 * 用于获取引入的接口信息
 * 
 * 参考 Spring Framework 的 IntroductionInfo 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface IntroductionInfo {
    
    /**
     * 获取引入的接口数组
     * 
     * @return 引入的接口数组
     */
    Class<?>[] getInterfaces();
}
