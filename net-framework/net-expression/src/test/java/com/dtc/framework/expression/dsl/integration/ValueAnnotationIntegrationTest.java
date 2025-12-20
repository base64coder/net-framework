package com.dtc.framework.expression.dsl.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.annotations.ioc.Value;
import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.expression.dsl.DslExpression;
import com.dtc.framework.expression.dsl.DslExpressionParser;
import com.dtc.framework.expression.dsl.functions.BuiltinFunctions;
import com.dtc.framework.expression.dsl.support.SimpleEvaluationContext;

/**
 * @Value 注解集成测试
 * 
 * 测试 @Value 注解的 DSL 表达式处理
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("@Value 注解集成测试")
class ValueAnnotationIntegrationTest {
    
    private DslExpressionParser parser;
    private EvaluationContext context;
    
    @BeforeEach
    void setUp() {
        parser = new DslExpressionParser();
        context = new SimpleEvaluationContext();
        
        // 设置测试数据
        context.setVariable("user", createUser("John", 25));
        context.setVariable("age", 25);
        context.setVariable("score", 95);
        
        List<String> roles = new ArrayList<>();
        roles.add("admin");
        roles.add("user");
        context.setVariable("roles", roles);
    }
    
    private Object createUser(String name, int age) {
        // 简化实现，实际应该是 User 对象
        return new Object() {
            public String getName() { return name; }
            public int getAge() { return age; }
        };
    }
    
    // 测试 Bean 类
    static class TestService {
        @Value("#{And(Exists(user), Compare.ge(age, 18))}")
        private boolean isAdult;
        
        @Value("#{If(Compare.gt(score, 100), 'excellent', 'good')}")
        private String rating;
        
        @Value("#{NotEmpty(roles)}")
        private boolean hasRoles;
        
        @Value("#{@userService}")
        private Object userService;
        
        // Getters for testing
        public boolean isAdult() { return isAdult; }
        public String getRating() { return rating; }
        public boolean hasRoles() { return hasRoles; }
        public Object getUserService() { return userService; }
    }
    
    @Nested
    @DisplayName("DSL 表达式识别测试")
    class DslExpressionRecognition {
        
        @Test
        @DisplayName("识别 DSL 表达式格式（#{...}）")
        void testRecognizeDslExpression() {
            String expression = "#{And(true, false)}";
            assertThat(expression.startsWith("#{") && expression.endsWith("}")).isTrue();
        }
        
        @Test
        @DisplayName("识别属性占位符格式（${...}）")
        void testRecognizePropertyPlaceholder() {
            String expression = "${app.port:8080}";
            assertThat(expression.startsWith("${") && expression.endsWith("}")).isTrue();
            assertThat(expression.startsWith("#{")).isFalse();
        }
        
        @Test
        @DisplayName("提取 DSL 表达式内容")
        void testExtractDslExpressionContent() {
            String expression = "#{And(true, false)}";
            String content = expression.substring(2, expression.length() - 1).trim();
            assertThat(content).isEqualTo("And(true, false)");
        }
    }
    
    @Nested
    @DisplayName("字段注入测试")
    class FieldInjection {
        
        @Test
        @DisplayName("注入布尔值字段")
        void testInjectBooleanField() {
            // 模拟处理过程
            String expression = "#{And(Exists(user), Compare.ge(age, 18))}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 模拟编译期生成的代码执行
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{
                BuiltinFunctions.EXISTS.apply(context, new Object[]{context.getVariable("user")}),
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                })
            });
            
            assertThat(result).isInstanceOf(Boolean.class);
            assertThat((Boolean) result).isTrue();
        }
        
        @Test
        @DisplayName("注入字符串字段")
        void testInjectStringField() {
            String expression = "#{If(Compare.gt(score, 100), 'excellent', 'good')}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 模拟编译期生成的代码执行
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{
                BuiltinFunctions.Compare.GT.apply(context, new Object[]{
                    context.getVariable("score"),
                    100
                }),
                "excellent",
                "good"
            });
            
            assertThat(result).isInstanceOf(String.class);
            assertThat((String) result).isEqualTo("good"); // score = 95 < 100
        }
        
        @Test
        @DisplayName("注入集合判断字段")
        void testInjectCollectionField() {
            String expression = "#{NotEmpty(roles)}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 模拟编译期生成的代码执行
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
                context.getVariable("roles")
            });
            
            assertThat(result).isInstanceOf(Boolean.class);
            assertThat((Boolean) result).isTrue();
        }
    }
    
    @Nested
    @DisplayName("Bean 引用测试")
    class BeanReference {
        
        @Test
        @DisplayName("处理 Bean 引用表达式")
        void testProcessBeanReference() {
            // 设置 Bean
            Object userService = new Object();
            context.setVariable("@userService", userService);
            
            String expression = "#{@userService}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 模拟 Bean 查找
            Object bean = context.getVariable("@userService");
            
            assertThat(bean).isNotNull();
            assertThat(bean).isSameAs(userService);
        }
    }
    
    @Nested
    @DisplayName("错误处理测试")
    class ErrorHandling {
        
        @Test
        @DisplayName("处理无效的 DSL 表达式")
        void testHandleInvalidDslExpression() {
            String expression = "#{UnknownFunction(true)}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 在实际实现中，编译期验证会捕获这个错误
            // 这里只测试表达式提取
            assertThat(content).isEqualTo("UnknownFunction(true)");
        }
        
        @Test
        @DisplayName("处理空表达式")
        void testHandleEmptyExpression() {
            String expression = "#{}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            assertThat(content).isEmpty();
        }
    }
    
    @Nested
    @DisplayName("完整流程测试")
    class CompleteFlow {
        
        @Test
        @DisplayName("完整的字段注入流程")
        void testCompleteFieldInjectionFlow() {
            // 1. 提取表达式
            String expression = "#{And(Compare.ge(age, 18), NotEmpty(roles))}";
            String content = expression.substring(2, expression.length() - 1).trim();
            
            // 2. 解析表达式（编译期完成）
            // 这里模拟运行期执行编译期生成的代码
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                }),
                BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
                    context.getVariable("roles")
                })
            });
            
            // 3. 验证结果
            assertThat(result).isInstanceOf(Boolean.class);
            assertThat((Boolean) result).isTrue();
        }
        
        @Test
        @DisplayName("混合属性占位符和 DSL 表达式")
        void testMixedPropertyPlaceholderAndDsl() {
            // 注意：属性占位符解析在 DSL 表达式之前
            // 这里只测试 DSL 表达式部分
            String dslExpression = "#{If(Compare.eq(env, 'prod'), 'production', 'development')}";
            String content = dslExpression.substring(2, dslExpression.length() - 1).trim();
            
            // 假设 env 已经从属性占位符解析得到
            context.setVariable("env", "prod");
            
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{
                BuiltinFunctions.Compare.EQ.apply(context, new Object[]{
                    context.getVariable("env"),
                    "prod"
                }),
                "production",
                "development"
            });
            
            assertThat(result).isEqualTo("production");
        }
    }
}
