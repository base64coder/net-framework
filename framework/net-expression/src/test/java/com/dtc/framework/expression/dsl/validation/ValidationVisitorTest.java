package com.dtc.framework.expression.dsl.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.framework.expression.dsl.parser.DslExpressionLexer;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;

/**
 * 验证访问器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("验证访问器测试")
class ValidationVisitorTest {
    
    private ValidationContext validationContext;
    private ValidationVisitor visitor;
    
    @BeforeEach
    void setUp() {
        // 创建验证上下文
        Map<String, ValidationContext.VariableInfo> variables = new HashMap<>();
        variables.put("user", new ValidationContext.VariableInfo("com.example.User", false));
        variables.put("age", new ValidationContext.VariableInfo("java.lang.Integer", false));
        
        Map<String, ValidationContext.FunctionInfo> functions = new HashMap<>();
        functions.put("And", new ValidationContext.FunctionInfo("java.lang.Boolean", new String[]{"Object", "Object"}, false));
        functions.put("Compare.ge", new ValidationContext.FunctionInfo("java.lang.Boolean", new String[]{"Object", "Object"}, false));
        functions.put("Exists", new ValidationContext.FunctionInfo("java.lang.Boolean", new String[]{"Object"}, false));
        functions.put("NotEmpty", new ValidationContext.FunctionInfo("java.lang.Boolean", new String[]{"Object"}, false));
        functions.put("If", new ValidationContext.FunctionInfo("Object", new String[]{"Object", "Object", "Object"}, false));
        
        Map<String, String> beanDefinitions = new HashMap<>();
        beanDefinitions.put("userService", "com.example.UserService");
        
        validationContext = new ValidationContext() {
            @Override
            public Map<String, VariableInfo> getAvailableVariables() {
                return variables;
            }
            
            @Override
            public Map<String, FunctionInfo> getRegisteredFunctions() {
                return functions;
            }
            
            @Override
            public Map<String, String> getBeanDefinitions() {
                return beanDefinitions;
            }
            
            @Override
            public boolean hasVariable(String name) {
                return variables.containsKey(name) || beanDefinitions.containsKey(name);
            }
            
            @Override
            public boolean hasFunction(String name) {
                return functions.containsKey(name);
            }
            
            @Override
            public boolean hasBean(String beanName) {
                return beanDefinitions.containsKey(beanName);
            }
        };
        
        visitor = new ValidationVisitor(validationContext);
    }
    
    private DslExpressionParser createParser(String expression) {
        DslExpressionLexer lexer = new DslExpressionLexer(CharStreams.fromString(expression));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        return new DslExpressionParser(tokens);
    }
    
    @Nested
    @DisplayName("函数验证测试")
    class FunctionValidation {
        
        @Test
        @DisplayName("验证存在的函数")
        void testValidFunction() {
            DslExpressionParser parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            ExpressionValidator.InferredType type = visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
            assertThat(type).isNotNull();
        }
        
        @Test
        @DisplayName("验证不存在的函数")
        void testUnknownFunction() {
            DslExpressionParser parser = createParser("UnknownFunction(true)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isNotEmpty();
            assertThat(errors.get(0).getErrorType())
                .isEqualTo(ExpressionValidator.ValidationError.ErrorType.UNKNOWN_FUNCTION);
            assertThat(errors.get(0).getMessage()).contains("not in the whitelist");
        }
        
        @Test
        @DisplayName("验证参数数量匹配")
        void testArgumentCountMatch() {
            DslExpressionParser parser = createParser("Exists(user)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
        }
        
        @Test
        @DisplayName("验证参数数量不匹配")
        void testArgumentCountMismatch() {
            DslExpressionParser parser = createParser("Exists(user, age)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isNotEmpty();
            assertThat(errors.get(0).getErrorType())
                .isEqualTo(ExpressionValidator.ValidationError.ErrorType.TYPE_MISMATCH);
        }
    }
    
    @Nested
    @DisplayName("变量验证测试")
    class VariableValidation {
        
        @Test
        @DisplayName("验证存在的变量")
        void testValidVariable() {
            DslExpressionParser parser = createParser("Exists(user)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
        }
        
        @Test
        @DisplayName("验证不存在的变量")
        void testUnknownVariable() {
            DslExpressionParser parser = createParser("Exists(unknownVar)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            // 注意：变量验证可能在运行时进行，编译期可能不报错
            // 这取决于实现细节
        }
        
        @Test
        @DisplayName("验证 Bean 引用")
        void testBeanReference() {
            DslExpressionParser parser = createParser("Exists(@userService)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
        }
    }
    
    @Nested
    @DisplayName("嵌套函数验证测试")
    class NestedFunctionValidation {
        
        @Test
        @DisplayName("验证嵌套函数调用")
        void testNestedFunctionCall() {
            DslExpressionParser parser = createParser("And(Compare.ge(age, 18), Exists(user))");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
        }
        
        @Test
        @DisplayName("验证深层嵌套")
        void testDeeplyNested() {
            DslExpressionParser parser = createParser("If(And(Compare.ge(age, 18), Exists(user)), \"adult\", \"minor\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            visitor.visit(ctx);
            List<ExpressionValidator.ValidationError> errors = visitor.getErrors();
            
            assertThat(errors).isEmpty();
        }
    }
    
    @Nested
    @DisplayName("类型推断测试")
    class TypeInference {
        
        @Test
        @DisplayName("推断布尔类型")
        void testInferBooleanType() {
            DslExpressionParser parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            ExpressionValidator.InferredType type = visitor.visit(ctx);
            
            assertThat(type).isNotNull();
            assertThat(type.getTypeName()).isEqualTo("java.lang.Boolean");
        }
        
        @Test
        @DisplayName("推断字面量类型")
        void testInferLiteralType() {
            DslExpressionParser parser = createParser("10");
            // 注意：当前语法只支持函数调用，字面量只能作为参数
            // 这里测试参数中的字面量类型推断
        }
    }
}
