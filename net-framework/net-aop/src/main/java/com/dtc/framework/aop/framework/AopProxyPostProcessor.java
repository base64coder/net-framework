package com.dtc.framework.aop.framework;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.dtc.framework.aop.Advisor;
import com.dtc.framework.aop.MethodMatcher;
import com.dtc.framework.aop.Pointcut;
import com.dtc.framework.aop.PointcutAdvisor;
import com.dtc.framework.aop.support.SingletonTargetSource;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.BeanFactory;
import com.dtc.framework.beans.factory.BeanPostProcessor;

/**
 * AOP代理处理器
 * 支撑特性 7 (AOP拦截体系)
 */
public class AopProxyPostProcessor implements BeanPostProcessor {
    
    @Inject
    private BeanFactory beanFactory;
    
    private final DefaultAopProxyFactory proxyFactory = new DefaultAopProxyFactory();
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        // Avoid proxying infrastructure beans
        if (bean instanceof Advisor || bean instanceof AdvisedSupport || bean instanceof AopProxyFactory) {
            return bean;
        }
        
        // Find eligible advisors
        List<Advisor> advisors = findEligibleAdvisors(bean.getClass());
        if (advisors.isEmpty()) {
            return bean;
        }
        
        // Create proxy
        AdvisedSupport advised = new AdvisedSupport();
        advised.setTargetSource(new SingletonTargetSource(bean));
        for (Advisor advisor : advisors) {
            advised.addAdvisor(advisor);
        }
        
        // 设置 BeanFactory 引用，以便编译期代理可以获取 InterceptorRegistry
        try {
            InterceptorRegistry registry = beanFactory.getBean(InterceptorRegistry.class);
            if (registry != null) {
                advised.setInterceptorRegistry(registry);
            }
        } catch (Exception e) {
            // InterceptorRegistry 不存在，使用运行期 AOP
        }
        
        try {
            return proxyFactory.createAopProxy(advised).getProxy();
        } catch (Exception e) {
            throw new BeansException("Failed to create AOP proxy for bean " + beanName, e);
        }
    }
    
    private List<Advisor> findEligibleAdvisors(Class<?> beanClass) {
        List<Advisor> eligibleAdvisors = new ArrayList<>();
        
        // 使用 InterceptorRegistry 获取所有 Advisor
        try {
            InterceptorRegistry registry = beanFactory.getBean(InterceptorRegistry.class);
            if (registry != null) {
                // 从 InterceptorRegistry 获取所有 Advisor
                List<Advisor> registryAdvisors = registry.getAdvisors();
                for (Advisor advisor : registryAdvisors) {
                    if (canApply(advisor, beanClass)) {
                        eligibleAdvisors.add(advisor);
                    }
                }
            }
        } catch (Exception e) {
            // InterceptorRegistry 不存在，返回空列表
        }
        
        return eligibleAdvisors;
    }
    
    private boolean canApply(Advisor advisor, Class<?> targetClass) {
        if (advisor instanceof PointcutAdvisor) {
            PointcutAdvisor pa = (PointcutAdvisor) advisor;
            Pointcut pc = pa.getPointcut();
            if (!pc.getClassFilter().matches(targetClass)) {
                return false;
            }
            
            // Check if any method matches
            MethodMatcher mm = pc.getMethodMatcher();
            for (Method method : targetClass.getMethods()) { // Check all public methods (including inherited)
                if (mm.matches(method, targetClass)) {
                    return true;
                }
            }
            for (Method method : targetClass.getDeclaredMethods()) { // Check declared (protected/private)
                if (mm.matches(method, targetClass)) {
                    return true;
                }
            }
            
            return false;
        }
        return true;
    }
    
    // Placeholder for non-interface method to avoid compilation error if needed
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        return bean;
    }
}


