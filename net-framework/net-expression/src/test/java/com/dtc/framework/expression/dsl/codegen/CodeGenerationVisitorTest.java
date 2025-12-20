package com.dtc.framework.expression.dsl.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.framework.expression.dsl.parser.DslExpressionLexer;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;

/**
 * 代码生成访问器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("代码生成访问器测试")
class CodeGenerationVisitorTest {
    
    private CodeGenerationVisitor visitor;
    private static final String CONTEXT_VAR = "context";
    
    @BeforeEach
    void setUp() {
        visitor = new CodeGenerationVisitor(CONTEXT_VAR);
    }
    
    private DslExpressionParser createParser(String expression) {
        DslExpressionLexer lexer = new DslExpressionLexer(CharStreams.fromString(expression));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        return new DslExpressionParser(tokens);
    }
    
    @Nested
    @DisplayName("函数调用代码生成")
    class FunctionCallCodeGeneration {
        
        @Test
        @DisplayName("生成简单函数调用代码")
        void testGenerateSimpleFunctionCall() {
            DslExpressionParser parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("BuiltinFunctions");
            assertThat(code).contains("AND");
            assertThat(code).contains("apply");
            assertThat(code).contains(CONTEXT_VAR);
        }
        
        @Test
        @DisplayName("生成嵌套函数调用代码")
        void testGenerateNestedFunctionCall() {
            DslExpressionParser parser = createParser("And(Compare.ge(10, 5), Exists(user))");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("BuiltinFunctions");
        }
        
        @Test
        @DisplayName("生成带 Bean 引用的代码")
        void testGenerateWithBeanReference() {
            DslExpressionParser parser = createParser("Exists(@userService)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("getBean");
            assertThat(code).contains("userService");
        }
        
        @Test
        @DisplayName("生成带变量引用的代码")
        void testGenerateWithVariableReference() {
            DslExpressionParser parser = createParser("Exists(user)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("getVariable");
            assertThat(code).contains("user");
        }
    }
    
    @Nested
    @DisplayName("字面量代码生成")
    class LiteralCodeGeneration {
        
        @Test
        @DisplayName("生成字符串字面量代码")
        void testGenerateStringLiteral() {
            DslExpressionParser parser = createParser("StartsWith(\"Hello\", \"He\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("\"Hello\"");
            assertThat(code).contains("\"He\"");
        }
        
        @Test
        @DisplayName("生成数字字面量代码")
        void testGenerateNumberLiteral() {
            DslExpressionParser parser = createParser("Compare.ge(10, 5)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("10");
            assertThat(code).contains("5");
        }
        
        @Test
        @DisplayName("生成布尔字面量代码")
        void testGenerateBooleanLiteral() {
            DslExpressionParser parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("true");
            assertThat(code).contains("false");
        }
        
        @Test
        @DisplayName("生成 null 字面量代码")
        void testGenerateNullLiteral() {
            DslExpressionParser parser = createParser("Exists(null)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("null");
        }
    }
    
    @Nested
    @DisplayName("参数列表代码生成")
    class ArgumentListCodeGeneration {
        
        @Test
        @DisplayName("生成空参数列表代码")
        void testGenerateEmptyArgumentList() {
            // 注意：当前语法要求函数调用，但可以没有参数
            // 实际测试需要根据语法调整
        }
        
        @Test
        @DisplayName("生成多个参数代码")
        void testGenerateMultipleArguments() {
            DslExpressionParser parser = createParser("And(true, true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("new Object[]{");
        }
        
        @Test
        @DisplayName("生成混合类型参数代码")
        void testGenerateMixedTypeArguments() {
            DslExpressionParser parser = createParser("If(Compare.ge(10, 5), \"yes\", \"no\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("new Object[]{");
        }
    }
    
    @Nested
    @DisplayName("嵌套函数代码生成")
    class NestedFunctionCodeGeneration {
        
        @Test
        @DisplayName("生成嵌套函数调用代码")
        void testGenerateNestedFunctionCall() {
            DslExpressionParser parser = createParser("And(Compare.ge(age, 18), Exists(user))");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            // 应该包含嵌套的函数调用
            assertThat(code).contains("BuiltinFunctions");
        }
        
        @Test
        @DisplayName("生成深层嵌套代码")
        void testGenerateDeeplyNested() {
            DslExpressionParser parser = createParser("If(And(Compare.ge(age, 18), Exists(user)), \"adult\", \"minor\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("BuiltinFunctions");
        }
    }
    
    @Nested
    @DisplayName("特殊函数名代码生成")
    class SpecialFunctionNameCodeGeneration {
        
        @Test
        @DisplayName("生成嵌套函数名代码（Compare.ge）")
        void testGenerateNestedFunctionName() {
            DslExpressionParser parser = createParser("Compare.ge(10, 5)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            
            String code = visitor.visit(ctx);
            
            assertThat(code).isNotNull();
            assertThat(code).contains("Compare");
            assertThat(code).contains("GE");
        }
    }
}
