package com.dtc.framework.beans.factory.bytecode;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 轻量反射工具，替代已移除的 beans 字节码工具类。
 */
public final class ReflectionUtils {

    private ReflectionUtils() {
    }

    @Nullable
    public static Object invokeMethod(@NotNull Object target, @NotNull Method method, Object... args) throws Exception {
        method.setAccessible(true);
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof Exception) {
                throw (Exception) c;
            }
            throw new RuntimeException(c != null ? c : e);
        }
    }

    public static void setField(@NotNull Object target, @NotNull Field field, @Nullable Object value) throws Exception {
        field.setAccessible(true);
        field.set(target, value);
    }

    @Nullable
    public static Object getField(@NotNull Object target, @NotNull Field field) throws Exception {
        field.setAccessible(true);
        return field.get(target);
    }

    public static <T> T newInstance(@NotNull Constructor<T> constructor, @Nullable Object[] args) throws Exception {
        constructor.setAccessible(true);
        try {
            return constructor.newInstance(args != null ? args : new Object[0]);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause();
            if (c instanceof Exception) {
                throw (Exception) c;
            }
            throw new RuntimeException(c != null ? c : e);
        }
    }
}
