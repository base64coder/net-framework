package com.dtc.framework.persistent.internal;

import java.lang.reflect.Field;

/**
 * 替代已移除的 net-beans {@code ReflectionUtils}，供持久化层字段读写（占位）。
 */
public final class PersistReflect {

    private PersistReflect() {
    }

    public static Object getField(Object target, Field field) throws IllegalAccessException {
        if (target == null || field == null) {
            return null;
        }
        field.setAccessible(true);
        return field.get(target);
    }

    public static void setField(Object target, Field field, Object value) throws IllegalAccessException {
        if (target == null || field == null) {
            return;
        }
        field.setAccessible(true);
        field.set(target, value);
    }
}
