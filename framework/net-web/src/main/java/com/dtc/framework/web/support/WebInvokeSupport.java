package com.dtc.framework.web.support;

import java.lang.reflect.Method;

/**
 * 替代已移除的 net-beans {@code ReflectionUtils}，用于 Web 层方法调用（占位）。
 */
public final class WebInvokeSupport {

    private WebInvokeSupport() {
    }

    public static Object invokeMethod(Object target, Method method, Object[] args) throws Throwable {
        if (method == null) {
            throw new IllegalArgumentException("method is null");
        }
        method.setAccessible(true);
        try {
            return method.invoke(target, args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable c = e.getCause();
            throw c != null ? c : e;
        }
    }
}
