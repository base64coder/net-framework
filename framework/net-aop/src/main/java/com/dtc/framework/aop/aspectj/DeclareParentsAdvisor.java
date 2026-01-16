package com.dtc.framework.aop.aspectj;

import com.dtc.framework.aop.Advice;
import com.dtc.framework.aop.ClassFilter;
import com.dtc.framework.aop.IntroductionAdvisor;
import com.dtc.framework.aop.IntroductionInterceptor;
import com.dtc.framework.aop.support.ClassFilters;
import com.dtc.framework.aop.support.DelegatingIntroductionInterceptor;
import com.dtc.framework.aop.support.TypePatternClassFilter;

/**
 * 声明父类增强器
 * 
 * 实现 AspectJ 注解风格的 @DeclareParents 行为。
 * 用于为匹配的类型引入新的接口。
 * 
 * 参考 Spring Framework 的 DeclareParentsAdvisor 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DeclareParentsAdvisor implements IntroductionAdvisor {
    
    private final Advice advice;
    private final Class<?> introducedInterface;
    private final ClassFilter typePatternClassFilter;
    
    /**
     * 创建声明父类增强器
     * 
     * @param interfaceType 要引入的接口类型
     * @param typePattern 类型模式（AspectJ 类型模式表达式）
     * @param defaultImpl 默认实现类
     */
    public DeclareParentsAdvisor(Class<?> interfaceType, String typePattern, Class<?> defaultImpl) {
        this(interfaceType, typePattern, 
             new com.dtc.framework.aop.support.DelegatePerTargetObjectIntroductionInterceptor(
                 defaultImpl, interfaceType));
    }
    
    /**
     * 创建声明父类增强器
     * 
     * @param interfaceType 要引入的接口类型
     * @param typePattern 类型模式（AspectJ 类型模式表达式）
     * @param delegateRef 委托对象引用
     */
    public DeclareParentsAdvisor(Class<?> interfaceType, String typePattern, Object delegateRef) {
        this(interfaceType, typePattern, new DelegatingIntroductionInterceptor(delegateRef));
    }
    
    /**
     * 私有构造函数，用于共享公共代码
     * 
     * @param interfaceType 要引入的接口类型
     * @param typePattern 类型模式
     * @param interceptor 委托拦截器
     */
    private DeclareParentsAdvisor(Class<?> interfaceType, String typePattern, 
                                  IntroductionInterceptor interceptor) {
        this.advice = interceptor;
        this.introducedInterface = interfaceType;
        
        // 创建类型模式过滤器
        ClassFilter typePatternFilter = new TypePatternClassFilter(typePattern);
        // 排除已经实现了该接口的类
        ClassFilter exclusion = (clazz -> !this.introducedInterface.isAssignableFrom(clazz));
        this.typePatternClassFilter = ClassFilters.intersection(typePatternFilter, exclusion);
    }
    
    @Override
    public ClassFilter getClassFilter() {
        return typePatternClassFilter;
    }
    
    @Override
    public void validateInterfaces() throws IllegalArgumentException {
        // 验证由 IntroductionInterceptor 处理
    }
    
    @Override
    public Advice getAdvice() {
        return advice;
    }
    
    @Override
    public Class<?>[] getInterfaces() {
        return new Class<?>[] {introducedInterface};
    }
}
