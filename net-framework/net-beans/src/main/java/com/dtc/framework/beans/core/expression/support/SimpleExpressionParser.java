package com.dtc.framework.beans.core.expression.support;

import com.dtc.framework.beans.core.expression.Expression;
import com.dtc.framework.beans.core.expression.ExpressionParser;

/**
 * 简单表达式解析器实现
 * 
 * 优先使用 DSL 表达式解析器（编译期验证的函数式调用）
 * 只支持 DSL 表达式格式：#{FunctionName(arg1, arg2)}
 * 
 * 支持的表达式格式：
 * 1. DSL 表达式: #{FunctionName(arg1, arg2)} - 使用 DSL 解析器
 * 2. 属性占位符: ${property.name} - 由属性解析器处理（不在本类处理）
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class SimpleExpressionParser implements ExpressionParser {
    
    // DSL 表达式解析器（延迟加载，避免循环依赖）
    private static volatile ExpressionParser dslParser;
    
    private static ExpressionParser getDslParser() {
        if (dslParser == null) {
            synchronized (SimpleExpressionParser.class) {
                if (dslParser == null) {
                    try {
                        // 尝试加载 DSL 表达式解析器
                        Class<?> dslParserClass = Class.forName(
                            "com.dtc.framework.expression.dsl.DslExpressionParser"
                        );
                        dslParser = (ExpressionParser) dslParserClass.getDeclaredConstructor().newInstance();
                    } catch (Exception e) {
                        // DSL 模块未加载，抛出异常
                        throw new IllegalStateException(
                            "DSL expression parser not available. " +
                            "Please ensure net-expression module is on the classpath.", e);
                    }
                }
            }
        }
        return dslParser;
    }
    
    @Override
    public Expression parseExpression(String expressionString) throws ParseException {
        return parseExpression(expressionString, null);
    }
    
    @Override
    public Expression parseExpression(String expressionString, ParserContext context) throws ParseException {
        if (expressionString == null || expressionString.trim().isEmpty()) {
            throw new ParseException("Expression string must not be null or empty");
        }
        
        // 检查是否是 DSL 表达式（#{FunctionName(...)} 格式）
        String trimmed = expressionString.trim();
        if (trimmed.startsWith("#{") && trimmed.endsWith("}")) {
            String dslContent = trimmed.substring(2, trimmed.length() - 1).trim();
            
            // 使用 DSL 解析器
            ExpressionParser dslParser = getDslParser();
            
            // 检查是否是函数调用格式（简单启发式检查）
            if (dslContent.matches("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)?\\s*\\(.*\\)$")) {
                return dslParser.parseExpression(dslContent, context);
            } else {
                throw new ParseException(
                    "Invalid DSL expression format. " +
                    "DSL expressions must be function calls: #{FunctionName(arg1, arg2)}. " +
                    "Got: " + expressionString);
            }
        }
        
        // 非 DSL 表达式格式，抛出异常
        throw new ParseException(
            "Only DSL expressions (#{FunctionName(...)}) are supported. " +
            "For property placeholders, use ${property.name} format. " +
            "Got: " + expressionString);
    }
}
