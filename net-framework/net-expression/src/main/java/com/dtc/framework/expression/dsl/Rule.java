package com.dtc.framework.expression.dsl;

import com.dtc.framework.beans.core.expression.EvaluationContext;

/**
 * 规则接口
 * 
 * 表示一个可评估的规则表达式
 * 所有 DSL 表达式都必须是函数调用，返回 Rule 实例
 * 
 * 示例：
 * - `And(Exists(user), Compare.ge(user.age, 18))`
 * - `If(Compare.gt(score, 100), "excellent", "good")`
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@FunctionalInterface
public interface Rule {
    
    /**
     * 评估规则
     * 
     * @param context 评估上下文
     * @return 评估结果
     */
    Object evaluate(EvaluationContext context);
    
    /**
     * 评估规则（带类型）
     * 
     * @param context 评估上下文
     * @param targetType 目标类型
     * @return 评估结果
     */
    default <T> T evaluate(EvaluationContext context, Class<T> targetType) {
        Object result = evaluate(context);
        if (result == null) {
            return null;
        }
        if (targetType != null && targetType.isInstance(result)) {
            return targetType.cast(result);
        }
        throw new ClassCastException("Cannot cast " + result.getClass() + " to " + targetType);
    }
}
