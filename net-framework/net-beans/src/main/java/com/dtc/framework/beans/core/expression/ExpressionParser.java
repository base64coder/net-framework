package com.dtc.framework.beans.core.expression;

/**
 * 表达式解析器接口
 * 将表达式字符串解析为可评估的编译表达式
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface ExpressionParser {
    
    /**
     * 解析表达式字符串并返回 Expression 对象
     * 
     * @param expressionString 原始表达式字符串
     * @return 解析后的 Expression
     * @throws ParseException 如果解析时发生异常
     */
    Expression parseExpression(String expressionString) throws ParseException;
    
    /**
     * 解析表达式字符串并返回 Expression 对象
     * 
     * @param expressionString 原始表达式字符串
     * @param context 影响表达式解析例程的上下文
     * @return 解析后的 Expression
     * @throws ParseException 如果解析时发生异常
     */
    Expression parseExpression(String expressionString, ParserContext context) throws ParseException;
    
    /**
     * 解析上下文
     */
    interface ParserContext {
        boolean isTemplate();
        String getExpressionPrefix();
        String getExpressionSuffix();
    }
    
    /**
     * 解析异常
     */
    class ParseException extends Exception {
        public ParseException(String message) {
            super(message);
        }
        
        public ParseException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

