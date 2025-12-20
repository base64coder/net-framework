package com.dtc.framework.expression.dsl.support;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dtc.api.annotations.Nullable;
import com.dtc.framework.beans.core.expression.EvaluationContext;

/**
 * 简单评估上下文实现
 * 
 * 用于 DSL 表达式的评估上下文
 * 支持配置属性解析器（StringValueResolver）用于 GetProperty 函数
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class SimpleEvaluationContext implements EvaluationContext {
    
    private TypedValue rootObject = new TypedValue(null);
    private final Map<String, Object> variables = new HashMap<>();
    
    /**
     * 配置属性解析器（可选）
     * 用于 GetProperty 函数解析配置属性值
     */
    @Nullable
    private Object stringValueResolver; // 使用 Object 类型避免循环依赖
    
    @Override
    public TypedValue getRootObject() {
        return rootObject;
    }
    
    @Override
    public void setRootObject(@Nullable Object rootObject) {
        this.rootObject = new TypedValue(rootObject);
    }
    
    @Override
    public List<PropertyAccessor> getPropertyAccessors() {
        return Collections.emptyList();
    }
    
    @Override
    public void setVariable(String name, @Nullable Object value) {
        variables.put(name, value);
    }
    
    @Override
    @Nullable
    public Object lookupVariable(String name) {
        return variables.get(name);
    }
    
    /**
     * 设置配置属性解析器
     * 
     * @param resolver 配置属性解析器（StringValueResolver 接口实现）
     */
    public void setStringValueResolver(@Nullable Object resolver) {
        this.stringValueResolver = resolver;
    }
    
    /**
     * 获取配置属性解析器
     * 
     * @return 配置属性解析器，如果未设置返回 null
     */
    @Nullable
    public Object getStringValueResolver() {
        return stringValueResolver;
    }
    
    /**
     * 解析配置属性值
     * 
     * @param propertyKey 配置属性键（支持 ${key} 或 key 格式）
     * @return 配置属性值，如果未找到返回 null
     */
    @Nullable
    public String resolveProperty(String propertyKey) {
        if (stringValueResolver == null) {
            return null;
        }
        
        try {
            // 移除 ${} 包装（如果存在）
            String key = propertyKey;
            if (key.startsWith("${") && key.endsWith("}")) {
                key = key.substring(2, key.length() - 1);
                // 处理默认值格式：key:defaultValue
                int colonIndex = key.indexOf(':');
                if (colonIndex > 0) {
                    key = key.substring(0, colonIndex);
                }
            }
            
            // 使用反射调用 resolveStringValue 方法（避免直接依赖）
            java.lang.reflect.Method method = stringValueResolver.getClass()
                .getMethod("resolveStringValue", String.class);
            Object result = method.invoke(stringValueResolver, key);
            return result != null ? result.toString() : null;
        } catch (Exception e) {
            // 解析失败，返回 null
            return null;
        }
    }
}
