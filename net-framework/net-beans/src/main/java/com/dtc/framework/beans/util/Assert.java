package com.dtc.framework.beans.util;

import com.dtc.api.annotations.Nullable;

/**
 * 断言工具类
 * 提供常用的断言方法，用于参数验证和前置条件检查
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class Assert {

    /**
     * 断言对象不为 null
     * 
     * @param object 要检查的对象
     * @param message 错误消息
     * @throws IllegalArgumentException 如果对象为 null
     */
    public static void notNull(@Nullable Object object, String message) {
        if (object == null) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言对象不为 null
     * 
     * @param object 要检查的对象
     * @throws IllegalArgumentException 如果对象为 null
     */
    public static void notNull(@Nullable Object object) {
        notNull(object, "[Assertion failed] - this argument is required; it must not be null");
    }

    /**
     * 断言对象为 null
     * 
     * @param object 要检查的对象
     * @param message 错误消息
     * @throws IllegalArgumentException 如果对象不为 null
     */
    public static void isNull(@Nullable Object object, String message) {
        if (object != null) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言对象为 null
     * 
     * @param object 要检查的对象
     * @throws IllegalArgumentException 如果对象不为 null
     */
    public static void isNull(@Nullable Object object) {
        isNull(object, "[Assertion failed] - the object argument must be null");
    }

    /**
     * 断言字符串不为空
     * 
     * @param text 要检查的字符串
     * @param message 错误消息
     * @throws IllegalArgumentException 如果字符串为 null 或空
     */
    public static void hasText(@Nullable String text, String message) {
        if (!StringUtils.hasText(text)) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言字符串不为空
     * 
     * @param text 要检查的字符串
     * @throws IllegalArgumentException 如果字符串为 null 或空
     */
    public static void hasText(@Nullable String text) {
        hasText(text, "[Assertion failed] - this String argument must have text; it must not be null, empty, or blank");
    }

    /**
     * 断言条件为 true
     * 
     * @param expression 要检查的条件
     * @param message 错误消息
     * @throws IllegalArgumentException 如果条件为 false
     */
    public static void isTrue(boolean expression, String message) {
        if (!expression) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言条件为 true
     * 
     * @param expression 要检查的条件
     * @throws IllegalArgumentException 如果条件为 false
     */
    public static void isTrue(boolean expression) {
        isTrue(expression, "[Assertion failed] - this expression must be true");
    }

    /**
     * 断言条件为 false
     * 
     * @param expression 要检查的条件
     * @param message 错误消息
     * @throws IllegalArgumentException 如果条件为 true
     */
    public static void isFalse(boolean expression, String message) {
        if (expression) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言条件为 false
     * 
     * @param expression 要检查的条件
     * @throws IllegalArgumentException 如果条件为 true
     */
    public static void isFalse(boolean expression) {
        isFalse(expression, "[Assertion failed] - this expression must be false");
    }

    /**
     * 断言数组不为空
     * 
     * @param array 要检查的数组
     * @param message 错误消息
     * @throws IllegalArgumentException 如果数组为 null 或空
     */
    public static void notEmptyArray(@Nullable Object[] array, String message) {
        if (CollectionUtils.isEmptyArray(array)) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言数组不为空
     * 
     * @param array 要检查的数组
     * @throws IllegalArgumentException 如果数组为 null 或空
     */
    public static void notEmptyArray(@Nullable Object[] array) {
        notEmptyArray(array, "[Assertion failed] - this array must not be empty: it must contain at least 1 element");
    }

    /**
     * 断言集合不为空
     * 
     * @param collection 要检查的集合
     * @param message 错误消息
     * @throws IllegalArgumentException 如果集合为 null 或空
     */
    public static void notEmptyCollection(@Nullable java.util.Collection<?> collection, String message) {
        if (CollectionUtils.isEmpty(collection)) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言集合不为空
     * 
     * @param collection 要检查的集合
     * @throws IllegalArgumentException 如果集合为 null 或空
     */
    public static void notEmptyCollection(@Nullable java.util.Collection<?> collection) {
        notEmptyCollection(collection, "[Assertion failed] - this collection must not be empty: it must contain at least 1 element");
    }

    /**
     * 断言 Map 不为空
     * 
     * @param map 要检查的 Map
     * @param message 错误消息
     * @throws IllegalArgumentException 如果 Map 为 null 或空
     */
    public static void notEmptyMap(@Nullable java.util.Map<?, ?> map, String message) {
        if (CollectionUtils.isEmptyMap(map)) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * 断言 Map 不为空
     * 
     * @param map 要检查的 Map
     * @throws IllegalArgumentException 如果 Map 为 null 或空
     */
    public static void notEmptyMap(@Nullable java.util.Map<?, ?> map) {
        notEmptyMap(map, "[Assertion failed] - this map must not be empty; it must contain at least one entry");
    }

    /**
     * 断言对象是指定类型的实例
     * 
     * @param type 期望的类型
     * @param obj 要检查的对象
     * @param message 错误消息
     * @throws IllegalArgumentException 如果对象不是指定类型的实例
     */
    public static void isInstanceOf(Class<?> type, @Nullable Object obj, String message) {
        notNull(type, "Type to check against must not be null");
        if (!type.isInstance(obj)) {
            throw new IllegalArgumentException(message != null ? message : 
                "Object of class [" + (obj != null ? obj.getClass().getName() : "null") + 
                "] must be an instance of " + type);
        }
    }

    /**
     * 断言对象是指定类型的实例
     * 
     * @param type 期望的类型
     * @param obj 要检查的对象
     * @throws IllegalArgumentException 如果对象不是指定类型的实例
     */
    public static void isInstanceOf(Class<?> type, @Nullable Object obj) {
        isInstanceOf(type, obj, null);
    }

    /**
     * 断言对象可以赋值给指定类型
     * 
     * @param superType 期望的父类型
     * @param subType 要检查的子类型
     * @param message 错误消息
     * @throws IllegalArgumentException 如果类型不兼容
     */
    public static void isAssignable(Class<?> superType, @Nullable Class<?> subType, String message) {
        notNull(superType, "Super type to check against must not be null");
        if (subType == null || !superType.isAssignableFrom(subType)) {
            throw new IllegalArgumentException(message != null ? message :
                subType + " is not assignable to " + superType);
        }
    }

    /**
     * 断言对象可以赋值给指定类型
     * 
     * @param superType 期望的父类型
     * @param subType 要检查的子类型
     * @throws IllegalArgumentException 如果类型不兼容
     */
    public static void isAssignable(Class<?> superType, @Nullable Class<?> subType) {
        isAssignable(superType, subType, null);
    }

    /**
     * 断言状态为 true
     * 
     * @param expression 要检查的状态
     * @param message 错误消息
     * @throws IllegalStateException 如果状态为 false
     */
    public static void state(boolean expression, String message) {
        if (!expression) {
            throw new IllegalStateException(message);
        }
    }

    /**
     * 断言状态为 true
     * 
     * @param expression 要检查的状态
     * @throws IllegalStateException 如果状态为 false
     */
    public static void state(boolean expression) {
        state(expression, "[Assertion failed] - this state invariant must be true");
    }
}

