package com.dtc.framework.beans.core.convert;

import com.dtc.api.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Collection;
import java.util.Map;

/**
 * 类型描述符
 * 提供关于源和目标类型的上下文信息
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class TypeDescriptor {
    
    private final Class<?> type;
    @Nullable
    private final java.lang.reflect.Type genericType;
    
    public TypeDescriptor(Class<?> type) {
        this(type, null);
    }
    
    public TypeDescriptor(Class<?> type, @Nullable java.lang.reflect.Type genericType) {
        if (type == null) {
            throw new IllegalArgumentException("Type must not be null");
        }
        this.type = type;
        this.genericType = genericType;
    }
    
    public static TypeDescriptor valueOf(Class<?> type) {
        return new TypeDescriptor(type);
    }
    
    public static TypeDescriptor forObject(@Nullable Object source) {
        if (source == null) {
            return new TypeDescriptor(Object.class);
        }
        return new TypeDescriptor(source.getClass());
    }
    
    public static TypeDescriptor forField(Field field) {
        return new TypeDescriptor(field.getType(), field.getGenericType());
    }
    
    public static TypeDescriptor forMethodParameter(Method method, int parameterIndex) {
        Parameter[] parameters = method.getParameters();
        if (parameterIndex < 0 || parameterIndex >= parameters.length) {
            throw new IllegalArgumentException("Invalid parameter index: " + parameterIndex);
        }
        Parameter param = parameters[parameterIndex];
        return new TypeDescriptor(param.getType(), param.getParameterizedType());
    }
    
    public static TypeDescriptor forMethodReturnType(Method method) {
        return new TypeDescriptor(method.getReturnType(), method.getGenericReturnType());
    }
    
    public Class<?> getType() {
        return this.type;
    }
    
    @Nullable
    public java.lang.reflect.Type getGenericType() {
        return this.genericType;
    }
    
    public Class<?> getObjectType() {
        return this.type;
    }
    
    public boolean isCollection() {
        return Collection.class.isAssignableFrom(this.type);
    }
    
    public boolean isMap() {
        return Map.class.isAssignableFrom(this.type);
    }
    
    public boolean isArray() {
        return this.type.isArray();
    }
    
    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof TypeDescriptor)) {
            return false;
        }
        TypeDescriptor otherDesc = (TypeDescriptor) other;
        return (this.type.equals(otherDesc.type) &&
                (this.genericType == null ? otherDesc.genericType == null :
                 this.genericType.equals(otherDesc.genericType)));
    }
    
    @Override
    public int hashCode() {
        return this.type.hashCode() + (this.genericType != null ? this.genericType.hashCode() : 0);
    }
    
    @Override
    public String toString() {
        return "TypeDescriptor[" + this.type.getName() + "]";
    }
}

