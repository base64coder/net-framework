package com.dtc.framework.beans.core.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.core.expression.support.SimpleExpressionParser;

/**
 * SimpleExpressionParser 详细测试
 */
class SimpleExpressionParserTest {

    private SimpleExpressionParser parser;

    @BeforeEach
    void setUp() {
        parser = new SimpleExpressionParser();
    }

    @Test
    void testParseExpressionWithParserContext() throws Exception {
        ExpressionParser.ParserContext context = new ExpressionParser.ParserContext() {
            @Override
            public boolean isTemplate() {
                return false;
            }
            
            @Override
            public String getExpressionPrefix() {
                return "#{";
            }
            
            @Override
            public String getExpressionSuffix() {
                return "}";
            }
        };
        
        // 测试 DSL 表达式格式
        Expression expr = parser.parseExpression("And(true, false)", context);
        assertNotNull(expr);
    }

    @Test
    void testDslExpressionGetValue() throws Exception {
        // 测试 DSL 表达式评估
        // 注意：SimpleExpressionParser 现在只支持 DSL 表达式格式
        assertThrows(ExpressionParser.ParseException.class, () -> {
            parser.parseExpression("name");
        });
    }

    @Test
    void testExpressionGetValueWithContextAndType() throws Exception {
        // 注意：属性访问已迁移到 DSL 表达式格式
        // 旧格式 #{bean.age} 不再支持，需要使用 DSL 函数调用
        // 这里测试 DSL 表达式格式
        TestBean bean = new TestBean();
        bean.setAge(25);
        
        // 使用 DSL 表达式格式（需要 GetProperty 函数或直接使用 Bean 引用）
        // 这里仅测试解析，实际使用需要添加 GetProperty 函数
        assertThrows(ExpressionParser.ParseException.class, () -> {
            parser.parseExpression("#{bean.age}");
        });
    }

    @Test
    void testExpressionGetValueTypeMismatch() throws Exception {
        TestBean bean = new TestBean();
        bean.setName("test");
        
        Expression expr = parser.parseExpression("name");
        SimpleEvaluationContext context = new SimpleEvaluationContext();
        context.setRootObject(bean);
        
        assertThrows(Expression.EvaluationException.class, () -> {
            expr.getValue(context, Integer.class);
        });
    }

    @Test
    void testExpressionGetExpressionString() throws Exception {
        String exprString = "test expression";
        Expression expr = parser.parseExpression(exprString);
        
        assertEquals(exprString, expr.getExpressionString());
    }

    // 测试用的 Bean
    static class TestBean {
        private String name;
        private int age;
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public int getAge() {
            return age;
        }
        
        public void setAge(int age) {
            this.age = age;
        }
    }
    
    // 简单的 EvaluationContext 实现
    static class SimpleEvaluationContext implements EvaluationContext {
        private EvaluationContext.TypedValue rootObject = new EvaluationContext.TypedValue(null);
        private final java.util.Map<String, Object> variables = new java.util.HashMap<>();
        
        @Override
        public EvaluationContext.TypedValue getRootObject() {
            return rootObject;
        }
        
        @Override
        public void setRootObject(Object rootObject) {
            this.rootObject = new EvaluationContext.TypedValue(rootObject);
        }
        
        @Override
        public java.util.List<EvaluationContext.PropertyAccessor> getPropertyAccessors() {
            return java.util.Collections.emptyList();
        }
        
        @Override
        public void setVariable(String name, Object value) {
            variables.put(name, value);
        }
        
        @Override
        public Object lookupVariable(String name) {
            return variables.get(name);
        }
    }
}

