package com.dtc.framework.expression.dsl;

import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.beans.core.expression.Expression;

/**
 * DSL 表达式接口
 * 
 * 这是编译期生成的表达式类的接口
 * 所有编译期生成的表达式类都实现此接口
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface DslExpression extends Expression {
    
    /**
     * 获取表达式的原始字符串
     */
    String getExpressionString();
    
    /**
     * 评估表达式
     * 
     * @param context 评估上下文
     * @return 评估结果
     */
    Object evaluate(EvaluationContext context);
    
    /**
     * 评估表达式（带类型）
     * 
     * @param context 评估上下文
     * @param targetType 目标类型
     * @return 评估结果
     */
    <T> T evaluate(EvaluationContext context, Class<T> targetType);
}
