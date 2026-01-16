package com.dtc.framework.expression.dsl.codegen;

import com.dtc.framework.expression.dsl.validation.ValidationResult;

/**
 * 表达式代码生成器
 * 
 * 将验证通过的表达式转换为 Java 代码
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ExpressionCodeGenerator {
    
    /**
     * 生成表达式评估代码
     * 
     * @param expressionString 表达式字符串
     * @param validationResult 验证结果
     * @param className 生成的类名
     * @param packageName 包名
     * @return 生成的 Java 源代码
     */
    String generateCode(String expressionString, 
                        ValidationResult validationResult,
                        String className, 
                        String packageName);
    
    /**
     * 生成表达式评估方法体
     * 
     * @param expressionString 表达式字符串
     * @param validationResult 验证结果
     * @return 方法体代码
     */
    String generateMethodBody(String expressionString, ValidationResult validationResult);
}
