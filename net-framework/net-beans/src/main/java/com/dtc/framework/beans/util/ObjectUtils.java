package com.dtc.framework.beans.util;

import com.dtc.api.annotations.Nullable;

import java.util.Arrays;

/**
 * 对象工具类
 * 提供常用的对象操作方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ObjectUtils {

    /**
     * 检查对象是否为 null
     */
    public static boolean isNull(@Nullable Object obj) {
        return obj == null;
    }

    /**
     * 检查对象是否不为 null
     */
    public static boolean isNotNull(@Nullable Object obj) {
        return obj != null;
    }

    /**
     * 检查对象数组是否包含 null
     */
    public static boolean containsNull(@Nullable Object... array) {
        if (array == null) {
            return true;
        }
        for (Object obj : array) {
            if (obj == null) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取对象的哈希码，null 安全
     */
    public static int nullSafeHashCode(@Nullable Object obj) {
        if (obj == null) {
            return 0;
        }
        if (obj.getClass().isArray()) {
            if (obj instanceof Object[]) {
                return nullSafeHashCode((Object[]) obj);
            }
            if (obj instanceof boolean[]) {
                return Arrays.hashCode((boolean[]) obj);
            }
            if (obj instanceof byte[]) {
                return Arrays.hashCode((byte[]) obj);
            }
            if (obj instanceof char[]) {
                return Arrays.hashCode((char[]) obj);
            }
            if (obj instanceof double[]) {
                return Arrays.hashCode((double[]) obj);
            }
            if (obj instanceof float[]) {
                return Arrays.hashCode((float[]) obj);
            }
            if (obj instanceof int[]) {
                return Arrays.hashCode((int[]) obj);
            }
            if (obj instanceof long[]) {
                return Arrays.hashCode((long[]) obj);
            }
            if (obj instanceof short[]) {
                return Arrays.hashCode((short[]) obj);
            }
        }
        return obj.hashCode();
    }

    /**
     * 获取对象数组的哈希码，null 安全
     */
    public static int nullSafeHashCode(@Nullable Object[] array) {
        if (array == null) {
            return 0;
        }
        int hash = 7;
        for (Object element : array) {
            hash = 31 * hash + nullSafeHashCode(element);
        }
        return hash;
    }

    /**
     * 比较两个对象是否相等，null 安全
     */
    public static boolean nullSafeEquals(@Nullable Object o1, @Nullable Object o2) {
        if (o1 == o2) {
            return true;
        }
        if (o1 == null || o2 == null) {
            return false;
        }
        if (o1.equals(o2)) {
            return true;
        }
        if (o1.getClass().isArray() && o2.getClass().isArray()) {
            return arrayEquals(o1, o2);
        }
        return false;
    }

    /**
     * 比较两个数组是否相等
     */
    private static boolean arrayEquals(Object o1, Object o2) {
        if (o1 instanceof Object[] && o2 instanceof Object[]) {
            return Arrays.equals((Object[]) o1, (Object[]) o2);
        }
        if (o1 instanceof boolean[] && o2 instanceof boolean[]) {
            return Arrays.equals((boolean[]) o1, (boolean[]) o2);
        }
        if (o1 instanceof byte[] && o2 instanceof byte[]) {
            return Arrays.equals((byte[]) o1, (byte[]) o2);
        }
        if (o1 instanceof char[] && o2 instanceof char[]) {
            return Arrays.equals((char[]) o1, (char[]) o2);
        }
        if (o1 instanceof double[] && o2 instanceof double[]) {
            return Arrays.equals((double[]) o1, (double[]) o2);
        }
        if (o1 instanceof float[] && o2 instanceof float[]) {
            return Arrays.equals((float[]) o1, (float[]) o2);
        }
        if (o1 instanceof int[] && o2 instanceof int[]) {
            return Arrays.equals((int[]) o1, (int[]) o2);
        }
        if (o1 instanceof long[] && o2 instanceof long[]) {
            return Arrays.equals((long[]) o1, (long[]) o2);
        }
        if (o1 instanceof short[] && o2 instanceof short[]) {
            return Arrays.equals((short[]) o1, (short[]) o2);
        }
        return false;
    }

    /**
     * 获取对象的字符串表示，null 安全
     */
    @Nullable
    public static String nullSafeToString(@Nullable Object obj) {
        if (obj == null) {
            return "null";
        }
        if (obj instanceof String) {
            return (String) obj;
        }
        if (obj.getClass().isArray()) {
            return nullSafeToString(obj);
        }
        return obj.toString();
    }

    /**
     * 获取对象数组的字符串表示，null 安全
     */
    @Nullable
    public static String nullSafeToString(@Nullable Object[] array) {
        if (array == null) {
            return "null";
        }
        int length = array.length;
        if (length == 0) {
            return "{}";
        }
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        for (int i = 0; i < length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(array[i]);
        }
        sb.append('}');
        return sb.toString();
    }

    /**
     * 获取对象的类名，null 安全
     */
    @Nullable
    public static String nullSafeClassName(@Nullable Object obj) {
        return obj != null ? obj.getClass().getName() : "null";
    }

    /**
     * 获取对象的简单类名，null 安全
     */
    @Nullable
    public static String nullSafeSimpleClassName(@Nullable Object obj) {
        return obj != null ? obj.getClass().getSimpleName() : "null";
    }

    /**
     * 返回第一个非 null 的对象
     */
    @SafeVarargs
    @Nullable
    public static <T> T firstNonNull(@Nullable T... values) {
        if (values != null) {
            for (T value : values) {
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    /**
     * 返回默认值（如果对象为 null）
     */
    @Nullable
    public static <T> T defaultIfNull(@Nullable T value, @Nullable T defaultValue) {
        return value != null ? value : defaultValue;
    }

    /**
     * 检查对象是否为数组
     */
    public static boolean isArray(@Nullable Object obj) {
        return obj != null && obj.getClass().isArray();
    }

    /**
     * 检查对象是否为基本类型数组
     */
    public static boolean isPrimitiveArray(@Nullable Object obj) {
        if (obj == null || !obj.getClass().isArray()) {
            return false;
        }
        Class<?> componentType = obj.getClass().getComponentType();
        return componentType != null && componentType.isPrimitive();
    }
}

