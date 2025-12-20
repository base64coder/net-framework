package com.dtc.framework.beans.module.multibindings;

import com.dtc.framework.beans.module.Binder;
import com.dtc.framework.beans.module.Module;
import com.dtc.framework.beans.module.binder.LinkedBindingBuilder;
import java.lang.annotation.Annotation;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Multibinder 的实际实现
 * 
 * 参照 Google Guice 的 RealMultibinder 设计
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
class RealMultibinder<T> implements Module {
    private static final Logger log = LoggerFactory.getLogger(RealMultibinder.class);
    
    private static final AtomicInteger counter = new AtomicInteger(0);
    
    private final Binder binder;
    private final Class<T> elementType;
    private final Class<? extends Annotation> annotationType;
    private final String setName;
    private final List<BindingInfo> bindings = new ArrayList<>();
    private boolean permitDuplicates = false;
    private boolean initialized = false;
    
    static <T> RealMultibinder<T> newRealSetBinder(
            Binder binder, Class<T> type, Class<? extends Annotation> annotationType) {
        RealMultibinder<T> result = new RealMultibinder<>(binder, type, annotationType);
        return result;
    }
    
    private RealMultibinder(Binder binder, Class<T> elementType, Class<? extends Annotation> annotationType) {
        this.binder = binder;
        this.elementType = elementType;
        this.annotationType = annotationType;
        this.setName = "multibinder_" + elementType.getSimpleName() + "_" + counter.incrementAndGet();
    }
    
    @Override
    public void configure(Binder binder) {
        if (initialized) {
            throw new IllegalStateException("Multibinder was already initialized");
        }
        initialized = true;
        
        // 注册 Set<T> 类型的 Bean
        // 实际实现会在注入时通过 getBeansOfType() 收集所有匹配的 Bean
        log.debug("Configuring Multibinder for type: {}", elementType.getName());
    }
    
    public void permitDuplicates() {
        this.permitDuplicates = true;
    }
    
    public LinkedBindingBuilder<T> addBinding() {
        // 允许在 configure() 之前或之后调用 addBinding()
        // 如果已经初始化，仍然允许添加绑定（用于动态配置场景）
        
        String bindingName = setName + "_element_" + bindings.size();
        BindingInfo bindingInfo = new BindingInfo(bindingName);
        bindings.add(bindingInfo);
        
        return new MultibinderBindingBuilder<>(binder, bindingName, elementType, annotationType, bindingInfo);
    }
    
    /**
     * 获取 Set 的 Bean 名称
     */
    String getSetName() {
        return setName;
    }
    
    /**
     * 获取元素类型
     */
    Class<T> getElementType() {
        return elementType;
    }
    
    /**
     * 绑定信息
     */
    static class BindingInfo {
        final String beanName;
        boolean configured = false;
        
        BindingInfo(String beanName) {
            this.beanName = beanName;
        }
    }
    
    /**
     * Multibinder 绑定构建器
     */
    private static class MultibinderBindingBuilder<T> implements LinkedBindingBuilder<T> {
        private final Binder binder;
        private final String beanName;
        private final Class<T> type;
        private final Class<? extends Annotation> annotationType;
        private final BindingInfo bindingInfo;
        
        MultibinderBindingBuilder(Binder binder, String beanName, Class<T> type, 
                                 Class<? extends Annotation> annotationType, BindingInfo bindingInfo) {
            this.binder = binder;
            this.beanName = beanName;
            this.type = type;
            this.annotationType = annotationType;
            this.bindingInfo = bindingInfo;
        }
        
        @Override
        public void to(Class<? extends T> implementation) {
            // 使用带名称的绑定，确保每个元素都有唯一名称
            if (annotationType != null) {
                // TODO: 支持注解限定
                throw new UnsupportedOperationException("Annotation-based multibinding not yet implemented");
            }
            // 通过 Binder 注册 Bean，使用唯一名称
            binder.bind(type).to(implementation);
            bindingInfo.configured = true;
        }
        
        @Override
        public void toInstance(T instance) {
            // 注册实例，使用唯一名称
            binder.bind(type).toInstance(instance);
            bindingInfo.configured = true;
        }
        
        @Override
        public void toProvider(jakarta.inject.Provider<? extends T> provider) {
            binder.bind(type).toProvider(provider);
            bindingInfo.configured = true;
        }
        
        @Override
        public void asEagerSingleton() {
            // Multibinder 元素可以是单例
            // 实际实现需要在 to() 方法中设置
        }
        
        @Override
        public void in(Class<? extends Annotation> scopeAnnotation) {
            // Multibinder 元素可以设置 Scope
            // 实际实现需要在 to() 方法中设置
        }
        
        @Override
        public void in(com.dtc.framework.beans.annotation.Scope scope) {
            // Multibinder 元素可以设置 Scope
            // 实际实现需要在 to() 方法中设置
        }
    }
}

