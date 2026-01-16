package com.dtc.framework.aop.framework;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.ClassFilter;
import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.MethodMatcher;
import com.dtc.framework.aop.Ordered;
import com.dtc.framework.aop.Pointcut;
import com.dtc.framework.aop.PointcutAdvisor;
import com.dtc.framework.aop.support.AnnotationMatchingPointcut;
import com.dtc.framework.aop.support.DefaultPointcutAdvisor;
import com.dtc.framework.beans.module.matcher.Matcher;

/**
 * 拦截器注册表
 * 
 * 统一管理所有拦截器，支持优先级和顺序控制
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
public class InterceptorRegistry {
    
    private final List<Advisor> advisors = new CopyOnWriteArrayList<>();
    
    /**
     * 注册拦截器
     * 
     * @param classMatcher 类匹配器
     * @param methodMatcher 方法匹配器
     * @param interceptors 拦截器数组
     */
    public void register(Matcher classMatcher, Matcher methodMatcher, Object... interceptors) {
        for (Object interceptor : interceptors) {
            MethodInterceptor methodInterceptor = adaptInterceptor(interceptor);
            Pointcut pointcut = createPointcut(classMatcher, methodMatcher);
            Advisor advisor = new DefaultPointcutAdvisor(pointcut, methodInterceptor);
            advisors.add(advisor);
        }
        
        // 按优先级排序
        sortAdvisors();
    }
    
    /**
     * 注册基于注解的拦截器
     * 
     * @param annotationType 注解类型
     * @param interceptor 拦截器
     */
    public void register(Class<? extends Annotation> annotationType, MethodInterceptor interceptor) {
        Pointcut pointcut = new AnnotationMatchingPointcut(annotationType);
        Advisor advisor = new DefaultPointcutAdvisor(pointcut, interceptor);
        advisors.add(advisor);
        sortAdvisors();
    }
    
    /**
     * 查找匹配的拦截器
     * 
     * @param targetClass 目标类
     * @param method 目标方法
     * @return 匹配的拦截器列表（已按优先级排序）
     */
    public List<MethodInterceptor> findInterceptors(Class<?> targetClass, Method method) {
        List<MethodInterceptor> result = new ArrayList<>();
        
        for (Advisor advisor : advisors) {
            if (advisor instanceof PointcutAdvisor) {
                PointcutAdvisor pa = (PointcutAdvisor) advisor;
                Pointcut pointcut = pa.getPointcut();
                
                // 检查类匹配
                if (!pointcut.getClassFilter().matches(targetClass)) {
                    continue;
                }
                
                // 检查方法匹配
                if (pointcut.getMethodMatcher().matches(method, targetClass)) {
                    if (pa.getAdvice() instanceof MethodInterceptor) {
                        result.add((MethodInterceptor) pa.getAdvice());
                    }
                }
            }
        }
        
        // 按优先级排序
        result.sort(Comparator.comparingInt(MethodInterceptor::getOrder));
        
        return result;
    }
    
    /**
     * 获取所有 Advisor
     */
    public List<Advisor> getAdvisors() {
        return Collections.unmodifiableList(advisors);
    }
    
    /**
     * 直接注册 Advisor（用于 AspectJ 注解支持）
     * 
     * @param advisor Advisor 对象
     */
    public void addAdvisor(@NotNull Advisor advisor) {
        advisors.add(advisor);
        sortAdvisors();
    }
    
    /**
     * 按优先级排序 Advisor
     */
    private void sortAdvisors() {
        advisors.sort((a1, a2) -> {
            int order1 = getAdvisorOrder(a1);
            int order2 = getAdvisorOrder(a2);
            return Integer.compare(order1, order2);
        });
    }
    
    /**
     * 获取 Advisor 的优先级
     */
    private int getAdvisorOrder(Advisor advisor) {
        if (advisor instanceof PointcutAdvisor) {
            PointcutAdvisor pa = (PointcutAdvisor) advisor;
            if (pa.getAdvice() instanceof MethodInterceptor) {
                return ((MethodInterceptor) pa.getAdvice()).getOrder();
            }
        }
        return Ordered.LOWEST_PRECEDENCE;
    }
    
    /**
     * 适配拦截器为 MethodInterceptor
     */
    private MethodInterceptor adaptInterceptor(Object interceptor) {
        if (interceptor instanceof MethodInterceptor) {
            return (MethodInterceptor) interceptor;
        }
        
        throw new IllegalArgumentException(
            "Interceptor " + interceptor.getClass().getName() + 
            " must implement " + MethodInterceptor.class.getName());
    }
    
    /**
     * 创建 Pointcut
     */
    private Pointcut createPointcut(Matcher classMatcher, Matcher methodMatcher) {
        // 使用现有的 GuiceMatcherPointcut 适配器
        // 这里需要从 DefaultBinder 中提取逻辑
        return new MatcherPointcutAdapter(classMatcher, methodMatcher);
    }
    
    /**
     * Matcher 到 Pointcut 的适配器
     */
    private static class MatcherPointcutAdapter implements Pointcut {
        private final Matcher classMatcher;
        private final Matcher methodMatcher;
        private final ClassFilter classFilter;
        private final MethodMatcher methodMatcherImpl;
        
        public MatcherPointcutAdapter(Matcher classMatcher, Matcher methodMatcher) {
            this.classMatcher = classMatcher;
            this.methodMatcher = methodMatcher;
            this.classFilter = classMatcher::matches;
            this.methodMatcherImpl = methodMatcher::matches;
        }
        
        @Override
        public ClassFilter getClassFilter() {
            return classFilter;
        }
        
        @Override
        public MethodMatcher getMethodMatcher() {
            return methodMatcherImpl;
        }
    }
}
