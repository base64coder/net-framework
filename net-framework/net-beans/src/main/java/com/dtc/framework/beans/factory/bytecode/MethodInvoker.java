package com.dtc.framework.beans.factory.bytecode;

/**
 * 方法调用器接口
 * 替代 Method.invoke()，使用 ByteBuddy 优化性能
 */
public interface MethodInvoker {
    /**
     * 调用方法
     * 
     * @param target 目标对象
     * @param args 方法参数
     * @return 方法返回值
     * @throws Throwable 方法执行异常
     */
    Object invoke(Object target, Object... args) throws Throwable;
}

