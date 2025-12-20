package com.dtc.framework.expression.dsl;

import com.dtc.framework.beans.core.expression.EvaluationContext;

/**
 * 函数接口
 * 
 * 表示一个可调用的函数
 * 所有 DSL 函数都必须实现此接口
 * 
 * 示例：
 * - `Add(a, b)` - 数学运算
 * - `StartsWith(str, "A")` - 字符串操作
 * - `Max(a, b)` - 比较函数
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@FunctionalInterface
public interface Function {
    
    /**
     * 调用函数
     * 
     * @param context 评估上下文
     * @param args 参数数组
     * @return 函数返回值
     */
    Object apply(EvaluationContext context, Object[] args);
    
    /**
     * 获取函数名
     */
    default String getName() {
        return getClass().getSimpleName();
    }
    
    /**
     * 获取参数数量
     */
    default int getArity() {
        return -1; // 可变参数
    }
    
    /**
     * 获取返回类型
     */
    default Class<?> getReturnType() {
        return Object.class;
    }
}
