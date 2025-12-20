package com.dtc.framework.expression.dsl.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.expression.dsl.DslExpression;
import com.dtc.framework.expression.dsl.DslExpressionParser;
import com.dtc.framework.expression.dsl.functions.BuiltinFunctions;
import com.dtc.framework.expression.dsl.support.SimpleEvaluationContext;

/**
 * DSL 表达式集成测试
 * 
 * 测试完整的编译期和运行期流程
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("DSL 表达式集成测试")
class DslExpressionIntegrationTest {
    
    private DslExpressionParser parser;
    private EvaluationContext context;
    
    @BeforeEach
    void setUp() {
        parser = new DslExpressionParser();
        context = new SimpleEvaluationContext();
        
        // 设置上下文变量
        context.setVariable("user", createUser("John", 25));
        context.setVariable("age", 25);
        context.setVariable("score", 95);
        
        List<String> roles = new ArrayList<>();
        roles.add("admin");
        roles.add("user");
        context.setVariable("roles", roles);
    }
    
    private Map<String, Object> createUser(String name, int age) {
        Map<String, Object> user = new HashMap<>();
        user.put("name", name);
        user.put("age", age);
        user.put("active", true);
        return user;
    }
    
    @Nested
    @DisplayName("逻辑运算集成测试")
    class LogicalOperationsIntegration {
        
        @Test
        @DisplayName("And 函数完整流程")
        void testAnd_CompleteFlow() {
            // 注意：这里模拟编译期生成的代码
            // 实际使用中，代码会在编译期生成
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{
                BuiltinFunctions.EXISTS.apply(context, new Object[]{context.getVariable("user")}),
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                })
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Or 函数完整流程")
        void testOr_CompleteFlow() {
            Object result = BuiltinFunctions.OR.apply(context, new Object[]{
                false,
                true
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Not 函数完整流程")
        void testNot_CompleteFlow() {
            Object result = BuiltinFunctions.NOT.apply(context, new Object[]{false});
            assertThat(result).isEqualTo(true);
        }
    }
    
    @Nested
    @DisplayName("比较运算集成测试")
    class ComparisonOperationsIntegration {
        
        @Test
        @DisplayName("Compare.ge 完整流程")
        void testCompareGe_CompleteFlow() {
            Object result = BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                context.getVariable("age"),
                18
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.gt 完整流程")
        void testCompareGt_CompleteFlow() {
            Object result = BuiltinFunctions.Compare.GT.apply(context, new Object[]{
                context.getVariable("age"),
                20
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.eq 完整流程")
        void testCompareEq_CompleteFlow() {
            Object result = BuiltinFunctions.Compare.EQ.apply(context, new Object[]{
                context.getVariable("age"),
                25
            });
            
            assertThat(result).isEqualTo(true);
        }
    }
    
    @Nested
    @DisplayName("条件表达式集成测试")
    class ConditionalExpressionIntegration {
        
        @Test
        @DisplayName("If 函数完整流程 - 条件为 true")
        void testIf_TrueCondition() {
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                }),
                "adult",
                "minor"
            });
            
            assertThat(result).isEqualTo("adult");
        }
        
        @Test
        @DisplayName("If 函数完整流程 - 条件为 false")
        void testIf_FalseCondition() {
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{
                BuiltinFunctions.Compare.LT.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                }),
                "adult",
                "minor"
            });
            
            assertThat(result).isEqualTo("minor");
        }
    }
    
    @Nested
    @DisplayName("集合操作集成测试")
    class CollectionOperationsIntegration {
        
        @Test
        @DisplayName("NotEmpty 完整流程")
        void testNotEmpty_CompleteFlow() {
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
                context.getVariable("roles")
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("IsEmpty 完整流程")
        void testIsEmpty_CompleteFlow() {
            List<String> emptyList = new ArrayList<>();
            context.setVariable("emptyList", emptyList);
            
            Object result = BuiltinFunctions.IS_EMPTY.apply(context, new Object[]{
                context.getVariable("emptyList")
            });
            
            assertThat(result).isEqualTo(true);
        }
    }
    
    @Nested
    @DisplayName("字符串操作集成测试")
    class StringOperationsIntegration {
        
        @Test
        @DisplayName("StartsWith 完整流程")
        void testStartsWith_CompleteFlow() {
            context.setVariable("name", "Hello World");
            
            Object result = BuiltinFunctions.StringOps.STARTS_WITH.apply(context, new Object[]{
                context.getVariable("name"),
                "Hello"
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("EndsWith 完整流程")
        void testEndsWith_CompleteFlow() {
            context.setVariable("name", "Hello World");
            
            Object result = BuiltinFunctions.StringOps.ENDS_WITH.apply(context, new Object[]{
                context.getVariable("name"),
                "World"
            });
            
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Contains 完整流程")
        void testContains_CompleteFlow() {
            context.setVariable("name", "Hello World");
            
            Object result = BuiltinFunctions.StringOps.CONTAINS.apply(context, new Object[]{
                context.getVariable("name"),
                "lo Wo"
            });
            
            assertThat(result).isEqualTo(true);
        }
    }
    
    @Nested
    @DisplayName("数学运算集成测试")
    class MathOperationsIntegration {
        
        @Test
        @DisplayName("Add 完整流程")
        void testAdd_CompleteFlow() {
            Object result = BuiltinFunctions.Math.ADD.apply(context, new Object[]{
                context.getVariable("age"),
                5
            });
            
            assertThat(result).isInstanceOf(Double.class);
            assertThat((Double) result).isEqualTo(30.0);
        }
        
        @Test
        @DisplayName("Max 完整流程")
        void testMax_CompleteFlow() {
            Object result = BuiltinFunctions.Math.MAX.apply(context, new Object[]{
                context.getVariable("score"),
                100
            });
            
            assertThat(result).isInstanceOf(Double.class);
            assertThat((Double) result).isEqualTo(100.0);
        }
    }
    
    @Nested
    @DisplayName("复杂表达式集成测试")
    class ComplexExpressionIntegration {
        
        @Test
        @DisplayName("多层嵌套表达式")
        void testDeeplyNestedExpression() {
            // 模拟：If(And(Compare.ge(age, 18), NotEmpty(roles)), "adult", "minor")
            Object condition = BuiltinFunctions.AND.apply(context, new Object[]{
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("age"),
                    18
                }),
                BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
                    context.getVariable("roles")
                })
            });
            
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{
                condition,
                "adult",
                "minor"
            });
            
            assertThat(result).isEqualTo("adult");
        }
        
        @Test
        @DisplayName("组合多个条件")
        void testCombinedConditions() {
            // 模拟：And(Compare.ge(score, 90), NotEmpty(roles))
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{
                BuiltinFunctions.Compare.GE.apply(context, new Object[]{
                    context.getVariable("score"),
                    90
                }),
                BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
                    context.getVariable("roles")
                })
            });
            
            assertThat(result).isEqualTo(true);
        }
    }
}
