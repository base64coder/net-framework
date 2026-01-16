package com.dtc.framework.expression.dsl;

import com.dtc.framework.beans.core.expression.ExpressionParser;
import com.dtc.framework.beans.core.expression.Expression;

/**
 * DSL 表达式解析器
 * 
 * 运行时使用的解析器，优先使用编译期生成的表达式类
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class DslExpressionParser implements ExpressionParser {
    
    @Override
    public Expression parseExpression(String expressionString) throws ParseException {
        return parseExpression(expressionString, null);
    }
    
    @Override
    public Expression parseExpression(String expressionString, ParserContext context) throws ParseException {
        // 1. 尝试加载编译期生成的表达式类
        DslExpression compiledExpression = loadCompiledExpression(expressionString);
        if (compiledExpression != null) {
            return compiledExpression;
        }
        
        // 2. 降级到运行时解析（性能较低）
        return new RuntimeDslExpression(expressionString);
    }
    
    /**
     * 加载编译期生成的表达式类
     */
    private DslExpression loadCompiledExpression(String expressionString) {
        // TODO: 根据表达式字符串查找编译期生成的类
        // 可以通过类名约定或索引文件查找
        return null;
    }
    
    /**
     * 运行时 DSL 表达式（降级方案）
     */
    private static class RuntimeDslExpression implements DslExpression {
        private final String expressionString;
        
        public RuntimeDslExpression(String expressionString) {
            this.expressionString = expressionString;
        }
        
        @Override
        public String getExpressionString() {
            return expressionString;
        }
        
        @Override
        public Object evaluate(com.dtc.framework.beans.core.expression.EvaluationContext context) {
            // TODO: 运行时解析和评估（性能较低）
            throw new UnsupportedOperationException("Runtime expression evaluation not yet implemented. " +
                "Please use @Value annotation with DSL expression (#{FunctionName(...)}) to enable compile-time code generation.");
        }
        
        @Override
        public <T> T evaluate(com.dtc.framework.beans.core.expression.EvaluationContext context, Class<T> targetType) {
            Object result = evaluate(context);
            if (result == null) {
                return null;
            }
            if (targetType != null && targetType.isInstance(result)) {
                return targetType.cast(result);
            }
            throw new ClassCastException("Cannot cast " + result.getClass() + " to " + targetType);
        }
        
        // 实现 Expression 接口的其他方法...
        @Override
        public Object getValue() throws Expression.EvaluationException {
            return evaluate(null);
        }
        
        @Override
        public <T> T getValue(Class<T> desiredResultType) throws Expression.EvaluationException {
            return evaluate(null, desiredResultType);
        }
        
        @Override
        public Object getValue(Object rootObject) throws Expression.EvaluationException {
            com.dtc.framework.beans.core.expression.EvaluationContext context = 
                new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();
            context.setRootObject(rootObject);
            return evaluate(context);
        }
        
        @Override
        public <T> T getValue(Object rootObject, Class<T> desiredResultType) throws Expression.EvaluationException {
            com.dtc.framework.beans.core.expression.EvaluationContext context = 
                new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();
            context.setRootObject(rootObject);
            return evaluate(context, desiredResultType);
        }
        
        @Override
        public Object getValue(com.dtc.framework.beans.core.expression.EvaluationContext context) throws Expression.EvaluationException {
            return evaluate(context);
        }
        
        @Override
        public <T> T getValue(com.dtc.framework.beans.core.expression.EvaluationContext context, Class<T> desiredResultType) throws Expression.EvaluationException {
            return evaluate(context, desiredResultType);
        }
    }
}
