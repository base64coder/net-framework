package com.dtc.framework.expression.dsl.validation;

import java.util.HashSet;
import java.util.Set;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;

import com.dtc.framework.expression.dsl.parser.DslExpressionLexer;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;

/**
 * 基于 ANTLR 的表达式验证器
 * 
 * 功能：
 * 1. 解析表达式语法
 * 2. 验证变量、函数、类型
 * 3. 推断表达式类型
 * 4. 检测永远为 false 的条件
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AntlrExpressionValidator implements ExpressionValidator {
    
    @Override
    public ValidationResult validate(String expressionString, ValidationContext context) {
        Set<ValidationError> errors = new HashSet<>();
        
        try {
            // 1. 解析表达式
            DslExpressionLexer lexer = new DslExpressionLexer(CharStreams.fromString(expressionString));
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            DslExpressionParser parser = new DslExpressionParser(tokens);
            
            // 2. 构建语法树
            ParseTree tree = parser.expression();
            
            // 3. 验证表达式
            ValidationVisitor visitor = new ValidationVisitor(context);
            visitor.visit(tree);
            
            // 4. 收集错误
            errors.addAll(visitor.getErrors());
            
            // 5. 推断类型
            InferredType inferredType = visitor.getInferredType();
            
            return new ValidationResult(errors.isEmpty(), errors, inferredType);
            
        } catch (Exception e) {
            errors.add(new ValidationError(
                ErrorType.SYNTAX_ERROR,
                "Failed to parse expression: " + e.getMessage(),
                0, 0
            ));
            return new ValidationResult(false, errors, null);
        }
    }
}
