package com.dtc.framework.aop.support;

import com.dtc.framework.aop.Advice;
import com.dtc.framework.aop.ClassFilter;
import com.dtc.framework.aop.IntroductionAdvisor;
import com.dtc.framework.aop.IntroductionInterceptor;

/**
 * 默认引入增强器实现
 * 
 * 提供基本的引入功能实现
 * 
 * 参考 Spring Framework 的 DefaultIntroductionAdvisor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DefaultIntroductionAdvisor implements IntroductionAdvisor {
    
    private final Advice advice;
    private final Class<?>[] interfaces;
    private final ClassFilter classFilter;
    
    /**
     * 创建引入增强器
     * 
     * @param advice 引入建议（必须是 IntroductionInterceptor）
     * @param intf 要引入的接口
     */
    public DefaultIntroductionAdvisor(Advice advice, Class<?> intf) {
        this(advice, intf, ClassFilter.TRUE);
    }
    
    /**
     * 创建引入增强器
     * 
     * @param advice 引入建议（必须是 IntroductionInterceptor）
     * @param intf 要引入的接口
     * @param classFilter 类过滤器
     */
    public DefaultIntroductionAdvisor(Advice advice, Class<?> intf, ClassFilter classFilter) {
        if (advice instanceof IntroductionInterceptor) {
            this.advice = advice;
            this.interfaces = new Class<?>[] {intf};
            this.classFilter = classFilter;
        } else {
            throw new IllegalArgumentException("Advice must be an IntroductionInterceptor");
        }
    }
    
    /**
     * 创建引入增强器（支持多个接口）
     * 
     * @param advice 引入建议（必须是 IntroductionInterceptor）
     * @param interfaces 要引入的接口数组
     */
    public DefaultIntroductionAdvisor(Advice advice, Class<?>... interfaces) {
        this(advice, interfaces, ClassFilter.TRUE);
    }
    
    /**
     * 创建引入增强器（支持多个接口）
     * 
     * @param advice 引入建议（必须是 IntroductionInterceptor）
     * @param interfaces 要引入的接口数组
     * @param classFilter 类过滤器
     */
    public DefaultIntroductionAdvisor(Advice advice, Class<?>[] interfaces, ClassFilter classFilter) {
        if (advice instanceof IntroductionInterceptor) {
            this.advice = advice;
            this.interfaces = interfaces != null ? interfaces.clone() : new Class<?>[0];
            this.classFilter = classFilter;
        } else {
            throw new IllegalArgumentException("Advice must be an IntroductionInterceptor");
        }
    }
    
    @Override
    public Advice getAdvice() {
        return advice;
    }
    
    @Override
    public ClassFilter getClassFilter() {
        return classFilter;
    }
    
    @Override
    public Class<?>[] getInterfaces() {
        return interfaces.clone();
    }
    
    @Override
    public void validateInterfaces() throws IllegalArgumentException {
        IntroductionInterceptor introductionInterceptor = (IntroductionInterceptor) advice;
        for (Class<?> intf : interfaces) {
            if (!introductionInterceptor.implementsInterface(intf)) {
                throw new IllegalArgumentException(
                    "IntroductionInterceptor [" + introductionInterceptor.getClass().getName() +
                    "] does not implement interface [" + intf.getName() + "]");
            }
        }
    }
    
    @Override
    public String toString() {
        return getClass().getName() + ": " + 
               java.util.Arrays.toString(interfaces) + 
               "; advice [" + advice + "]";
    }
}
