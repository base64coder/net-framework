package com.dtc.framework.beans.core.convert.converter;

import com.dtc.framework.beans.core.convert.TypeDescriptor;

/**
 * 转换器注册表接口
 * 用于注册和管理转换器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface ConverterRegistry {
    
    /**
     * 添加一个转换器
     * 
     * @param converter 转换器
     */
    void addConverter(Converter<?, ?> converter);
    
    /**
     * 添加一个转换器（带源类型和目标类型）
     * 
     * @param sourceType 源类型
     * @param targetType 目标类型
     * @param converter 转换器
     */
    <S, T> void addConverter(Class<S> sourceType, Class<T> targetType, Converter<? super S, ? extends T> converter);
    
    /**
     * 移除转换器
     * 
     * @param sourceType 源类型
     * @param targetType 目标类型
     */
    void removeConverter(Class<?> sourceType, Class<?> targetType);
}

