package com.dtc.framework.beans.core.convert.converter;

import com.dtc.api.annotations.Nullable;

/**
 * 转换器接口
 * 将源类型 S 的对象转换为目标类型 T
 * 
 * <p>此接口的实现是线程安全的，可以共享
 * 
 * @param <S> 源类型
 * @param <T> 目标类型
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@FunctionalInterface
public interface Converter<S, T> {
    
    /**
     * 将源类型 S 的对象转换为目标类型 T
     * 
     * @param source 要转换的源对象，必须是 S 的实例（不为 null）
     * @return 转换后的对象，必须是 T 的实例（可能为 null）
     * @throws IllegalArgumentException 如果源无法转换为所需的目标类型
     */
    @Nullable T convert(S source);
    
    /**
     * 构造一个组合的 Converter，首先将此 Converter 应用于输入，
     * 然后将 after Converter 应用于结果
     * 
     * @param after 在此 Converter 之后应用的 Converter
     * @param <U> after Converter 和组合 Converter 的输出类型
     * @return 组合的 Converter
     */
    default <U> Converter<S, U> andThen(Converter<? super T, ? extends U> after) {
        if (after == null) {
            throw new IllegalArgumentException("'after' Converter must not be null");
        }
        return (S s) -> {
            T initialResult = convert(s);
            return (initialResult != null ? after.convert(initialResult) : null);
        };
    }
}

