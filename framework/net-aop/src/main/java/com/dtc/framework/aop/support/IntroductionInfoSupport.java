package com.dtc.framework.aop.support;

import java.util.HashSet;
import java.util.Set;

import com.dtc.framework.aop.DynamicIntroductionAdvice;

/**
 * 引入信息支持基类
 * 
 * 提供引入接口管理的通用实现
 * 
 * 参考 Spring Framework 的 IntroductionInfoSupport 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class IntroductionInfoSupport implements DynamicIntroductionAdvice {
    
    private final Set<Class<?>> publishedInterfaces = new HashSet<>();
    
    /**
     * 添加要发布的接口
     * 
     * @param intf 要添加的接口
     */
    public void implementInterface(Class<?> intf) {
        if (!intf.isInterface()) {
            throw new IllegalArgumentException("Class [" + intf.getName() + "] is not an interface");
        }
        publishedInterfaces.add(intf);
    }
    
    /**
     * 检查是否实现了指定的接口
     * 
     * @param intf 要检查的接口
     * @return 如果实现了该接口，返回 true；否则返回 false
     */
    @Override
    public boolean implementsInterface(Class<?> intf) {
        for (Class<?> publishedInterface : publishedInterfaces) {
            if (intf.isAssignableFrom(publishedInterface)) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * 获取所有发布的接口
     * 
     * @return 接口数组
     */
    public Class<?>[] getInterfaces() {
        return publishedInterfaces.toArray(new Class<?>[0]);
    }
}
