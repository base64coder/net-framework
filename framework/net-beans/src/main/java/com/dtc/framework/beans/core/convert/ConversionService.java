package com.dtc.framework.beans.core.convert;

import com.dtc.api.annotations.Nullable;

/**
 * 类型转换服务接口
 * 这是转换系统的入口点
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface ConversionService {
    
    /**
     * 如果 sourceType 的对象可以转换为 targetType，返回 true
     * 
     * @param sourceType 源类型（如果 source 为 null，可能为 null）
     * @param targetType 目标类型（必需）
     * @return 如果可以执行转换返回 true，否则返回 false
     * @throws IllegalArgumentException 如果 targetType 为 null
     */
    boolean canConvert(@Nullable Class<?> sourceType, Class<?> targetType);
    
    /**
     * 如果 sourceType 的对象可以转换为 targetType，返回 true
     * TypeDescriptor 提供关于源和目标位置的额外上下文信息
     * 
     * @param sourceType 源类型的上下文（如果 source 为 null，可能为 null）
     * @param targetType 目标类型的上下文（必需）
     * @return 如果可以执行转换返回 true，否则返回 false
     * @throws IllegalArgumentException 如果 targetType 为 null
     */
    boolean canConvert(@Nullable TypeDescriptor sourceType, TypeDescriptor targetType);
    
    /**
     * 将给定的 source 转换为指定的 targetType
     * 
     * @param source 要转换的源对象（可能为 null）
     * @param targetType 要转换到的目标类型（必需）
     * @return 转换后的对象，targetType 的实例（可能为 null）
     * @throws ConversionException 如果发生转换异常
     * @throws IllegalArgumentException 如果 targetType 为 null
     */
    <T> @Nullable T convert(@Nullable Object source, Class<T> targetType);
    
    /**
     * 将给定的 source 转换为指定的 targetType
     * 
     * @param source 要转换的源对象（可能为 null）
     * @param targetType 目标类型描述符
     * @return 转换后的值（可能为 null）
     * @throws ConversionException 如果发生转换异常
     */
    default @Nullable Object convert(@Nullable Object source, TypeDescriptor targetType) {
        return convert(source, TypeDescriptor.forObject(source), targetType);
    }
    
    /**
     * 将给定的 source 转换为指定的 targetType
     * TypeDescriptor 提供关于源和目标位置的额外上下文信息
     * 
     * @param source 要转换的源对象（可能为 null）
     * @param sourceType 源类型的上下文（如果 source 为 null，可能为 null）
     * @param targetType 目标类型的上下文（必需）
     * @return 转换后的对象，targetType 的实例（可能为 null）
     * @throws ConversionException 如果发生转换异常
     * @throws IllegalArgumentException 如果 targetType 为 null
     */
    @Nullable Object convert(@Nullable Object source, @Nullable TypeDescriptor sourceType, TypeDescriptor targetType);
}

