package com.dtc.framework.beans.core.convert.support;

import com.dtc.framework.beans.core.convert.ConversionException;
import com.dtc.framework.beans.core.convert.ConversionService;
import com.dtc.framework.beans.core.convert.TypeDescriptor;
import com.dtc.framework.beans.core.convert.converter.Converter;
import com.dtc.framework.beans.core.convert.converter.ConverterRegistry;
import com.dtc.api.annotations.Nullable;

import java.lang.reflect.Array;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 默认转换服务实现
 * 提供基本的类型转换功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class DefaultConversionService implements ConversionService, ConverterRegistry {
    
    private final Map<ConverterKey, Converter<?, ?>> converters = new ConcurrentHashMap<>();
    
    public DefaultConversionService() {
        addDefaultConverters();
    }
    
    @Override
    public boolean canConvert(@Nullable Class<?> sourceType, Class<?> targetType) {
        if (targetType == null) {
            throw new IllegalArgumentException("Target type must not be null");
        }
        if (sourceType == null) {
            return true; // null 可以转换为任何类型
        }
        if (targetType.isAssignableFrom(sourceType)) {
            return true; // 类型兼容
        }
        ConverterKey key = new ConverterKey(sourceType, targetType);
        if (converters.containsKey(key)) {
            return true;
        }
        // 检查基本类型转换是否可行
        return canConvertPrimitive(sourceType, targetType);
    }
    
    /**
     * 检查基本类型转换是否可行
     */
    private boolean canConvertPrimitive(Class<?> sourceType, Class<?> targetType) {
        // String 可以转换为基本类型和包装类型
        if (sourceType == String.class) {
            return isPrimitiveOrWrapper(targetType) || targetType == String.class;
        }
        // Number 可以转换为其他 Number 类型和 String
        if (Number.class.isAssignableFrom(sourceType)) {
            return Number.class.isAssignableFrom(targetType) || 
                   isPrimitiveOrWrapper(targetType) || 
                   targetType == String.class;
        }
        // 任何类型都可以转换为 String
        if (targetType == String.class) {
            return true;
        }
        return false;
    }
    
    /**
     * 检查是否为基本类型或包装类型
     */
    private boolean isPrimitiveOrWrapper(Class<?> type) {
        if (type.isPrimitive()) {
            return true;
        }
        return type == Boolean.class || type == Byte.class || type == Character.class ||
               type == Short.class || type == Integer.class || type == Long.class ||
               type == Float.class || type == Double.class;
    }
    
    @Override
    public boolean canConvert(@Nullable TypeDescriptor sourceType, TypeDescriptor targetType) {
        if (targetType == null) {
            throw new IllegalArgumentException("Target type must not be null");
        }
        if (sourceType == null) {
            return true;
        }
        return canConvert(sourceType.getType(), targetType.getType());
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public @Nullable <T> T convert(@Nullable Object source, Class<T> targetType) {
        if (source == null) {
            return null;
        }
        if (targetType == null) {
            throw new IllegalArgumentException("Target type must not be null");
        }
        if (targetType.isInstance(source)) {
            return (T) source;
        }
        
        ConverterKey key = new ConverterKey(source.getClass(), targetType);
        Converter<Object, T> converter = (Converter<Object, T>) converters.get(key);
        if (converter != null) {
            return converter.convert(source);
        }
        
        // 尝试基本类型转换
        return convertPrimitive(source, targetType);
    }
    
    @Override
    @SuppressWarnings("unchecked")
    public @Nullable Object convert(@Nullable Object source, @Nullable TypeDescriptor sourceType, TypeDescriptor targetType) {
        if (source == null) {
            return null;
        }
        if (targetType == null) {
            throw new IllegalArgumentException("Target type must not be null");
        }
        
        Class<?> sourceClass = sourceType != null ? sourceType.getType() : source.getClass();
        Class<?> targetClass = targetType.getType();
        
        if (targetClass.isAssignableFrom(sourceClass)) {
            return source;
        }
        
        ConverterKey key = new ConverterKey(sourceClass, targetClass);
        Converter<Object, Object> converter = (Converter<Object, Object>) converters.get(key);
        if (converter != null) {
            return converter.convert(source);
        }
        
        return convertPrimitive(source, targetClass);
    }
    
    @SuppressWarnings("unchecked")
    private <T> T convertPrimitive(Object source, Class<T> targetType) {
        if (source instanceof String) {
            return convertString((String) source, targetType);
        }
        if (source instanceof Number) {
            return convertNumber((Number) source, targetType);
        }
        if (targetType == String.class) {
            return (T) source.toString();
        }
        throw new ConversionException("Cannot convert from " + source.getClass().getName() + " to " + targetType.getName());
    }
    
    @SuppressWarnings("unchecked")
    private <T> T convertString(String source, Class<T> targetType) {
        if (targetType == String.class) {
            return (T) source;
        }
        if (targetType == Integer.class || targetType == int.class) {
            return (T) Integer.valueOf(source);
        }
        if (targetType == Long.class || targetType == long.class) {
            return (T) Long.valueOf(source);
        }
        if (targetType == Double.class || targetType == double.class) {
            return (T) Double.valueOf(source);
        }
        if (targetType == Float.class || targetType == float.class) {
            return (T) Float.valueOf(source);
        }
        if (targetType == Boolean.class || targetType == boolean.class) {
            return (T) Boolean.valueOf(source);
        }
        if (targetType == Character.class || targetType == char.class) {
            if (source.length() == 1) {
                return (T) Character.valueOf(source.charAt(0));
            }
        }
        if (targetType == Byte.class || targetType == byte.class) {
            return (T) Byte.valueOf(source);
        }
        if (targetType == Short.class || targetType == short.class) {
            return (T) Short.valueOf(source);
        }
        throw new ConversionException("Cannot convert String to " + targetType.getName());
    }
    
    @SuppressWarnings("unchecked")
    private <T> T convertNumber(Number source, Class<T> targetType) {
        if (targetType == Integer.class || targetType == int.class) {
            return (T) Integer.valueOf(source.intValue());
        }
        if (targetType == Long.class || targetType == long.class) {
            return (T) Long.valueOf(source.longValue());
        }
        if (targetType == Double.class || targetType == double.class) {
            return (T) Double.valueOf(source.doubleValue());
        }
        if (targetType == Float.class || targetType == float.class) {
            return (T) Float.valueOf(source.floatValue());
        }
        if (targetType == Short.class || targetType == short.class) {
            return (T) Short.valueOf(source.shortValue());
        }
        if (targetType == Byte.class || targetType == byte.class) {
            return (T) Byte.valueOf(source.byteValue());
        }
        if (targetType == String.class) {
            return (T) source.toString();
        }
        throw new ConversionException("Cannot convert Number to " + targetType.getName());
    }
    
    @Override
    public void addConverter(Converter<?, ?> converter) {
        // 需要从 Converter 接口获取类型信息
        // 这里简化实现，需要具体类型时使用 addConverter(Class, Class, Converter)
        throw new UnsupportedOperationException("Use addConverter(Class, Class, Converter) instead");
    }
    
    @Override
    public <S, T> void addConverter(Class<S> sourceType, Class<T> targetType, Converter<? super S, ? extends T> converter) {
        if (sourceType == null || targetType == null || converter == null) {
            throw new IllegalArgumentException("Source type, target type, and converter must not be null");
        }
        ConverterKey key = new ConverterKey(sourceType, targetType);
        converters.put(key, converter);
    }
    
    @Override
    public void removeConverter(Class<?> sourceType, Class<?> targetType) {
        ConverterKey key = new ConverterKey(sourceType, targetType);
        converters.remove(key);
    }
    
    /**
     * 添加默认转换器
     */
    private void addDefaultConverters() {
        // 基本类型转换器已在 convertPrimitive 中实现
        // 可以在这里添加更多默认转换器
    }
    
    /**
     * 转换器键
     */
    private static class ConverterKey {
        private final Class<?> sourceType;
        private final Class<?> targetType;
        
        public ConverterKey(Class<?> sourceType, Class<?> targetType) {
            this.sourceType = sourceType;
            this.targetType = targetType;
        }
        
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ConverterKey that = (ConverterKey) o;
            return sourceType.equals(that.sourceType) && targetType.equals(that.targetType);
        }
        
        @Override
        public int hashCode() {
            return sourceType.hashCode() * 31 + targetType.hashCode();
        }
    }
}

