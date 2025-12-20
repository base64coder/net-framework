package com.dtc.framework.aop.framework;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.dtc.framework.aop.Advice;
import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.AfterReturningAdvice;
import com.dtc.framework.aop.MethodBeforeAdvice;
import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.PointcutAdvisor;
import com.dtc.framework.aop.TargetSource;
import com.dtc.framework.aop.framework.adapter.AfterReturningAdviceInterceptor;
import com.dtc.framework.aop.framework.adapter.MethodBeforeAdviceInterceptor;

public class AdvisedSupport {
    private TargetSource targetSource;
    private final List<MethodInterceptor> methodInterceptors = new ArrayList<>();
    private final List<Advisor> advisors = new ArrayList<>();
    
    // InterceptorRegistry 引用（用于编译期代理）
    private InterceptorRegistry interceptorRegistry;
    
    // Config
    private boolean proxyTargetClass = false;

    public void setTargetSource(TargetSource targetSource) {
        this.targetSource = targetSource;
    }

    public TargetSource getTargetSource() {
        return targetSource;
    }

    public void addMethodInterceptor(MethodInterceptor interceptor) {
        methodInterceptors.add(interceptor);
    }
    
    public List<MethodInterceptor> getMethodInterceptors() {
        return Collections.unmodifiableList(methodInterceptors);
    }
    
    public void addAdvisor(Advisor advisor) {
        advisors.add(advisor);
    }
    
    public List<Advisor> getAdvisors() {
        return Collections.unmodifiableList(advisors);
    }
    
    public void setInterceptorRegistry(InterceptorRegistry interceptorRegistry) {
        this.interceptorRegistry = interceptorRegistry;
    }
    
    public InterceptorRegistry getInterceptorRegistry() {
        return interceptorRegistry;
    }

    public void setProxyTargetClass(boolean proxyTargetClass) {
        this.proxyTargetClass = proxyTargetClass;
    }

    public boolean isProxyTargetClass() {
        return proxyTargetClass;
    }
    
    public Class<?> getTargetClass() {
        return targetSource.getTargetClass();
    }

    public List<Object> getInterceptorsAndDynamicInterceptionAdvice(java.lang.reflect.Method method, Class<?> targetClass) {
        List<Object> interceptorList = new ArrayList<>();
        
        // 优先从 InterceptorRegistry 查找（新架构）
        // 注意：这里需要 BeanFactory，但 AdvisedSupport 没有直接访问
        // 所以先使用 Advisors，InterceptorRegistry 的查找在 AopProxyPostProcessor 中完成
        
        // Advisors first（包括从 InterceptorRegistry 注册的）
        for (Advisor advisor : advisors) {
            if (advisor instanceof PointcutAdvisor) {
                PointcutAdvisor pointcutAdvisor = (PointcutAdvisor) advisor;
                if (pointcutAdvisor.getPointcut().getClassFilter().matches(targetClass) &&
                    pointcutAdvisor.getPointcut().getMethodMatcher().matches(method, targetClass)) {
                    Advice advice = pointcutAdvisor.getAdvice();
                    if (advice instanceof MethodInterceptor) {
                        interceptorList.add(advice);
                    } else if (advice instanceof MethodBeforeAdvice) {
                        interceptorList.add(new MethodBeforeAdviceInterceptor((MethodBeforeAdvice) advice));
                    } else if (advice instanceof AfterReturningAdvice) {
                        interceptorList.add(new AfterReturningAdviceInterceptor((AfterReturningAdvice) advice));
                    }
                    // 注意：AspectJAfterAdvice 和 AspectJAfterThrowingAdvice 已经实现了 MethodInterceptor
                    // 所以它们会被上面的 instanceof MethodInterceptor 分支处理
                }
            }
        }
        
        // Direct interceptors
        interceptorList.addAll(methodInterceptors);
        
        // 按优先级排序（如果都是 MethodInterceptor）
        interceptorList.sort((a, b) -> {
            if (a instanceof MethodInterceptor && b instanceof MethodInterceptor) {
                return Integer.compare(
                    ((MethodInterceptor) a).getOrder(),
                    ((MethodInterceptor) b).getOrder()
                );
            }
            return 0;
        });
        
        return interceptorList;
    }
}

