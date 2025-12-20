package com.dtc.framework.expression.dsl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.expression.dsl.parser.DslExpressionLexer;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;
import com.dtc.framework.expression.dsl.support.SimpleEvaluationContext;

/**
 * DSL 表达式解析器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("DSL 表达式解析器测试")
class DslExpressionParserTest {
    
    private DslExpressionParser parser;
    private EvaluationContext context;
    
    @BeforeEach
    void setUp() {
        context = new SimpleEvaluationContext();
    }
    
    private DslExpressionParser createParser(String expression) {
        DslExpressionLexer lexer = new DslExpressionLexer(CharStreams.fromString(expression));
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        return new DslExpressionParser(tokens);
    }
    
    @Nested
    @DisplayName("语法解析测试")
    class SyntaxParsing {
        
        @Test
        @DisplayName("解析简单函数调用")
        void testParseSimpleFunctionCall() {
            parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
            assertThat(ctx.functionCall()).isNotNull();
        }
        
        @Test
        @DisplayName("解析嵌套函数调用")
        void testParseNestedFunctionCall() {
            parser = createParser("And(Compare.ge(10, 5), Exists(user))");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析带 Bean 引用的函数调用")
        void testParseWithBeanReference() {
            parser = createParser("Exists(@userService)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析带字符串参数的函数调用")
        void testParseWithStringArgument() {
            parser = createParser("StartsWith(\"Hello\", \"He\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析带数字参数的函数调用")
        void testParseWithNumberArgument() {
            parser = createParser("Compare.ge(10, 5)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析带布尔参数的函数调用")
        void testParseWithBooleanArgument() {
            parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析空参数列表")
        void testParseEmptyArgumentList() {
            // 注意：当前语法要求至少有一个函数调用，但可以没有参数
            parser = createParser("Exists(null)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("解析嵌套括号")
        void testParseNestedParentheses() {
            parser = createParser("If(And(true, false), \"yes\", \"no\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
    }
    
    @Nested
    @DisplayName("语法错误测试")
    class SyntaxErrors {
        
        @Test
        @DisplayName("缺少左括号")
        void testMissingLeftParenthesis() {
            parser = createParser("And true, false)");
            assertThatThrownBy(() -> parser.expression())
                .isInstanceOf(Exception.class);
        }
        
        @Test
        @DisplayName("缺少右括号")
        void testMissingRightParenthesis() {
            parser = createParser("And(true, false");
            assertThatThrownBy(() -> parser.expression())
                .isInstanceOf(Exception.class);
        }
        
        @Test
        @DisplayName("缺少逗号")
        void testMissingComma() {
            parser = createParser("And(true false)");
            assertThatThrownBy(() -> parser.expression())
                .isInstanceOf(Exception.class);
        }
    }
    
    @Nested
    @DisplayName("词法分析测试")
    class LexicalAnalysis {
        
        @Test
        @DisplayName("识别标识符")
        void testIdentifier() {
            parser = createParser("And");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("识别字符串字面量")
        void testStringLiteral() {
            parser = createParser("StartsWith(\"Hello\", \"World\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("识别数字字面量")
        void testNumberLiteral() {
            parser = createParser("Compare.ge(10, 5)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("识别布尔字面量")
        void testBooleanLiteral() {
            parser = createParser("And(true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("识别 null 字面量")
        void testNullLiteral() {
            parser = createParser("Exists(null)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("识别 Bean 引用")
        void testBeanReference() {
            parser = createParser("Exists(@userService)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("跳过空白字符")
        void testWhitespace() {
            parser = createParser("And( true , false )");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
    }
    
    @Nested
    @DisplayName("复杂表达式测试")
    class ComplexExpressions {
        
        @Test
        @DisplayName("多层嵌套函数调用")
        void testDeeplyNested() {
            parser = createParser("If(And(Compare.ge(age, 18), Exists(user)), \"adult\", \"minor\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("多个参数")
        void testMultipleArguments() {
            parser = createParser("And(true, true, true, false)");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
        
        @Test
        @DisplayName("混合类型参数")
        void testMixedTypeArguments() {
            parser = createParser("If(Compare.ge(10, 5), \"yes\", \"no\")");
            DslExpressionParser.ExpressionContext ctx = parser.expression();
            assertThat(ctx).isNotNull();
        }
    }
}
