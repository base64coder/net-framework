package com.dtc.framework.beans.core.expression;

import com.dtc.api.annotations.Nullable;

import java.util.List;

/**
 * 评估上下文接口
 * 表达式在评估上下文中执行
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface EvaluationContext {
    
    /**
     * 返回默认的根上下文对象
     * 未限定的属性、方法等应针对此对象解析
     * 
     * @return 根对象
     */
    TypedValue getRootObject();
    
    /**
     * 设置根对象
     * 
     * @param rootObject 根对象
     */
    void setRootObject(@Nullable Object rootObject);
    
    /**
     * 返回属性访问器列表
     * 
     * @return 属性访问器列表
     */
    List<PropertyAccessor> getPropertyAccessors();
    
    /**
     * 设置变量
     * 
     * @param name 变量名
     * @param value 变量值
     */
    void setVariable(String name, @Nullable Object value);
    
    /**
     * 获取变量
     * 
     * @param name 变量名
     * @return 变量值
     */
    @Nullable Object lookupVariable(String name);
    
    /**
     * 类型化值
     */
    class TypedValue {
        @Nullable
        private final Object value;
        @Nullable
        private final Class<?> type;
        
        public TypedValue(@Nullable Object value) {
            this(value, value != null ? value.getClass() : null);
        }
        
        public TypedValue(@Nullable Object value, @Nullable Class<?> type) {
            this.value = value;
            this.type = type;
        }
        
        @Nullable
        public Object getValue() {
            return this.value;
        }
        
        @Nullable
        public Class<?> getType() {
            return this.type;
        }
    }
    
    /**
     * 属性访问器接口
     */
    interface PropertyAccessor {
        boolean canRead(EvaluationContext context, @Nullable Object target, String name);
        @Nullable Object read(EvaluationContext context, @Nullable Object target, String name) throws Exception;
        boolean canWrite(EvaluationContext context, @Nullable Object target, String name);
        void write(EvaluationContext context, @Nullable Object target, String name, @Nullable Object newValue) throws Exception;
    }
}

