package com.dtc.framework.beans.core.expression;

import com.dtc.api.annotations.Nullable;

/**
 * 表达式接口
 * 能够针对上下文对象评估自身
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface Expression {
    
    /**
     * 返回用于创建此表达式的原始字符串（未修改）
     * 
     * @return 原始表达式字符串
     */
    String getExpressionString();
    
    /**
     * 在默认上下文中评估此表达式并返回评估结果
     * 
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    @Nullable Object getValue() throws EvaluationException;
    
    /**
     * 在默认上下文中评估此表达式并返回评估结果
     * 
     * @param desiredResultType 调用者希望结果成为的类型
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    <T> @Nullable T getValue(@Nullable Class<T> desiredResultType) throws EvaluationException;
    
    /**
     * 在默认上下文中针对指定的根对象评估此表达式并返回评估结果
     * 
     * @param rootObject 要评估表达式的根对象
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    @Nullable Object getValue(@Nullable Object rootObject) throws EvaluationException;
    
    /**
     * 在默认上下文中针对指定的根对象评估此表达式并返回评估结果
     * 
     * @param rootObject 要评估表达式的根对象
     * @param desiredResultType 调用者希望结果成为的类型
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    <T> @Nullable T getValue(@Nullable Object rootObject, @Nullable Class<T> desiredResultType) throws EvaluationException;
    
    /**
     * 在指定的评估上下文中评估此表达式并返回评估结果
     * 
     * @param context 评估上下文
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    @Nullable Object getValue(EvaluationContext context) throws EvaluationException;
    
    /**
     * 在指定的评估上下文中评估此表达式并返回评估结果
     * 
     * @param context 评估上下文
     * @param desiredResultType 调用者希望结果成为的类型
     * @return 评估结果
     * @throws EvaluationException 如果评估时出现问题
     */
    <T> @Nullable T getValue(EvaluationContext context, @Nullable Class<T> desiredResultType) throws EvaluationException;
    
    /**
     * 评估异常
     */
    class EvaluationException extends Exception {
        public EvaluationException(String message) {
            super(message);
        }
        
        public EvaluationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

