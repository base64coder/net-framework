package com.dtc.framework.expression.dsl.validation;

import java.util.Set;

/**
 * 表达式验证器接口
 * 
 * 用于编译期验证 DSL 表达式
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ExpressionValidator {
    
    /**
     * 验证表达式
     * 
     * @param expressionString 表达式字符串
     * @param context 验证上下文
     * @return 验证结果
     */
    ValidationResult validate(String expressionString, ValidationContext context);
    
    /**
     * 验证结果
     */
    class ValidationResult {
        private final boolean valid;
        private final Set<ValidationError> errors;
        private final InferredType inferredType;
        
        public ValidationResult(boolean valid, Set<ValidationError> errors, InferredType inferredType) {
            this.valid = valid;
            this.errors = errors;
            this.inferredType = inferredType;
        }
        
        public boolean isValid() {
            return valid;
        }
        
        public Set<ValidationError> getErrors() {
            return errors;
        }
        
        public InferredType getInferredType() {
            return inferredType;
        }
    }
    
    /**
     * 验证错误
     */
    class ValidationError {
        private final ErrorType type;
        private final String message;
        private final int line;
        private final int column;
        
        public ValidationError(ErrorType type, String message, int line, int column) {
            this.type = type;
            this.message = message;
            this.line = line;
            this.column = column;
        }
        
        public ErrorType getType() {
            return type;
        }
        
        public String getMessage() {
            return message;
        }
        
        public int getLine() {
            return line;
        }
        
        public int getColumn() {
            return column;
        }
        
        public enum ErrorType {
            UNKNOWN_VARIABLE,      // 变量不存在
            TYPE_MISMATCH,         // 类型不匹配
            UNKNOWN_FUNCTION,      // 函数未注册
            INVALID_RETURN_TYPE,   // 返回值类型不可用
            ALWAYS_FALSE_CONDITION, // 永远为 false 的条件
            DISABLED_FEATURE,      // 使用了被禁用的能力
            SYNTAX_ERROR           // 语法错误
        }
    }
    
    /**
     * 推断类型
     */
    class InferredType {
        private final String typeName;
        private final boolean nullable;
        
        public InferredType(String typeName, boolean nullable) {
            this.typeName = typeName;
            this.nullable = nullable;
        }
        
        public String getTypeName() {
            return typeName;
        }
        
        public boolean isNullable() {
            return nullable;
        }
    }
}
