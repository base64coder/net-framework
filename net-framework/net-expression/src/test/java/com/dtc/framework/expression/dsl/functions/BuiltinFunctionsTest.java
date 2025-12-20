package com.dtc.framework.expression.dsl.functions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.expression.dsl.support.SimpleEvaluationContext;

/**
 * 内置函数测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@DisplayName("内置函数测试")
class BuiltinFunctionsTest {
    
    private EvaluationContext context;
    
    @BeforeEach
    void setUp() {
        context = new SimpleEvaluationContext();
    }
    
    @Nested
    @DisplayName("逻辑运算函数")
    class LogicalFunctions {
        
        @Test
        @DisplayName("And - 两个参数都为 true")
        void testAnd_AllTrue() {
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{true, true});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("And - 一个参数为 false")
        void testAnd_OneFalse() {
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{true, false});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("And - 多个参数")
        void testAnd_MultipleArgs() {
            Object result = BuiltinFunctions.AND.apply(context, new Object[]{true, true, true, false});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("And - 参数数量不足")
        void testAnd_InsufficientArgs() {
            assertThatThrownBy(() -> BuiltinFunctions.AND.apply(context, new Object[]{true}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 2 arguments");
        }
        
        @Test
        @DisplayName("Or - 至少一个为 true")
        void testOr_OneTrue() {
            Object result = BuiltinFunctions.OR.apply(context, new Object[]{false, true});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Or - 全部为 false")
        void testOr_AllFalse() {
            Object result = BuiltinFunctions.OR.apply(context, new Object[]{false, false});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Not - true 变为 false")
        void testNot_True() {
            Object result = BuiltinFunctions.NOT.apply(context, new Object[]{true});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Not - false 变为 true")
        void testNot_False() {
            Object result = BuiltinFunctions.NOT.apply(context, new Object[]{false});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Not - 参数数量错误")
        void testNot_WrongArgCount() {
            assertThatThrownBy(() -> BuiltinFunctions.NOT.apply(context, new Object[]{true, false}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 1 argument");
        }
    }
    
    @Nested
    @DisplayName("比较运算函数")
    class CompareFunctions {
        
        @Test
        @DisplayName("Compare.ge - 大于等于")
        void testGe_Greater() {
            Object result = BuiltinFunctions.Compare.GE.apply(context, new Object[]{10, 5});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.ge - 等于")
        void testGe_Equal() {
            Object result = BuiltinFunctions.Compare.GE.apply(context, new Object[]{10, 10});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.ge - 小于")
        void testGe_Less() {
            Object result = BuiltinFunctions.Compare.GE.apply(context, new Object[]{5, 10});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Compare.gt - 大于")
        void testGt() {
            assertThat(BuiltinFunctions.Compare.GT.apply(context, new Object[]{10, 5})).isEqualTo(true);
            assertThat(BuiltinFunctions.Compare.GT.apply(context, new Object[]{10, 10})).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Compare.le - 小于等于")
        void testLe() {
            assertThat(BuiltinFunctions.Compare.LE.apply(context, new Object[]{5, 10})).isEqualTo(true);
            assertThat(BuiltinFunctions.Compare.LE.apply(context, new Object[]{10, 10})).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.lt - 小于")
        void testLt() {
            assertThat(BuiltinFunctions.Compare.LT.apply(context, new Object[]{5, 10})).isEqualTo(true);
            assertThat(BuiltinFunctions.Compare.LT.apply(context, new Object[]{10, 10})).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Compare.eq - 等于")
        void testEq() {
            assertThat(BuiltinFunctions.Compare.EQ.apply(context, new Object[]{10, 10})).isEqualTo(true);
            assertThat(BuiltinFunctions.Compare.EQ.apply(context, new Object[]{10, 5})).isEqualTo(false);
            assertThat(BuiltinFunctions.Compare.EQ.apply(context, new Object[]{null, null})).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Compare.ne - 不等于")
        void testNe() {
            assertThat(BuiltinFunctions.Compare.NE.apply(context, new Object[]{10, 5})).isEqualTo(true);
            assertThat(BuiltinFunctions.Compare.NE.apply(context, new Object[]{10, 10})).isEqualTo(false);
        }
        
        @Test
        @DisplayName("Compare - 参数类型错误")
        void testCompare_InvalidType() {
            assertThatThrownBy(() -> BuiltinFunctions.Compare.GE.apply(context, new Object[]{"10", 5}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Number");
        }
    }
    
    @Nested
    @DisplayName("存在性判断函数")
    class ExistenceFunctions {
        
        @Test
        @DisplayName("Exists - 非 null")
        void testExists_NotNull() {
            Object result = BuiltinFunctions.EXISTS.apply(context, new Object[]{"value"});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Exists - null")
        void testExists_Null() {
            Object result = BuiltinFunctions.EXISTS.apply(context, new Object[]{null});
            assertThat(result).isEqualTo(false);
        }
    }
    
    @Nested
    @DisplayName("集合判断函数")
    class CollectionFunctions {
        
        @Test
        @DisplayName("NotEmpty - 非空列表")
        void testNotEmpty_NonEmptyList() {
            List<String> list = new ArrayList<>();
            list.add("item");
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{list});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("NotEmpty - 空列表")
        void testNotEmpty_EmptyList() {
            List<String> list = new ArrayList<>();
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{list});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("NotEmpty - 非空 Map")
        void testNotEmpty_NonEmptyMap() {
            Map<String, String> map = new HashMap<>();
            map.put("key", "value");
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{map});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("NotEmpty - 非空字符串")
        void testNotEmpty_NonEmptyString() {
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{"hello"});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("NotEmpty - 空字符串")
        void testNotEmpty_EmptyString() {
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{""});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("NotEmpty - null")
        void testNotEmpty_Null() {
            Object result = BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{null});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("IsEmpty - 空列表")
        void testIsEmpty_EmptyList() {
            List<String> list = new ArrayList<>();
            Object result = BuiltinFunctions.IS_EMPTY.apply(context, new Object[]{list});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("IsEmpty - 非空列表")
        void testIsEmpty_NonEmptyList() {
            List<String> list = new ArrayList<>();
            list.add("item");
            Object result = BuiltinFunctions.IS_EMPTY.apply(context, new Object[]{list});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("NotEmpty - 无效类型")
        void testNotEmpty_InvalidType() {
            assertThatThrownBy(() -> BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{123}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Collection, Map, String, or Array");
        }
    }
    
    @Nested
    @DisplayName("字符串操作函数")
    class StringFunctions {
        
        @Test
        @DisplayName("StartsWith - 匹配前缀")
        void testStartsWith_Match() {
            Object result = BuiltinFunctions.StringOps.STARTS_WITH.apply(context, new Object[]{"Hello", "He"});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("StartsWith - 不匹配前缀")
        void testStartsWith_NoMatch() {
            Object result = BuiltinFunctions.StringOps.STARTS_WITH.apply(context, new Object[]{"Hello", "Wo"});
            assertThat(result).isEqualTo(false);
        }
        
        @Test
        @DisplayName("EndsWith - 匹配后缀")
        void testEndsWith_Match() {
            Object result = BuiltinFunctions.StringOps.ENDS_WITH.apply(context, new Object[]{"Hello", "lo"});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("Contains - 包含子字符串")
        void testContains_Match() {
            Object result = BuiltinFunctions.StringOps.CONTAINS.apply(context, new Object[]{"Hello", "ell"});
            assertThat(result).isEqualTo(true);
        }
        
        @Test
        @DisplayName("StringOps - 第一个参数不是字符串")
        void testStringOps_InvalidFirstArg() {
            assertThatThrownBy(() -> BuiltinFunctions.StringOps.STARTS_WITH.apply(context, new Object[]{123, "He"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("String");
        }
    }
    
    @Nested
    @DisplayName("条件表达式函数")
    class ConditionalFunctions {
        
        @Test
        @DisplayName("If - 条件为 true")
        void testIf_True() {
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{true, "yes", "no"});
            assertThat(result).isEqualTo("yes");
        }
        
        @Test
        @DisplayName("If - 条件为 false")
        void testIf_False() {
            Object result = BuiltinFunctions.IF.apply(context, new Object[]{false, "yes", "no"});
            assertThat(result).isEqualTo("no");
        }
        
        @Test
        @DisplayName("If - 条件不是布尔值")
        void testIf_InvalidCondition() {
            assertThatThrownBy(() -> BuiltinFunctions.IF.apply(context, new Object[]{"true", "yes", "no"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("boolean");
        }
        
        @Test
        @DisplayName("If - 参数数量错误")
        void testIf_WrongArgCount() {
            assertThatThrownBy(() -> BuiltinFunctions.IF.apply(context, new Object[]{true, "yes"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 3 arguments");
        }
    }
    
    @Nested
    @DisplayName("数学运算函数")
    class MathFunctions {
        
        @Test
        @DisplayName("Add - 加法")
        void testAdd() {
            Object result = BuiltinFunctions.Math.ADD.apply(context, new Object[]{10, 5});
            assertThat(result).isInstanceOf(Double.class);
            assertThat((Double) result).isEqualTo(15.0);
        }
        
        @Test
        @DisplayName("Subtract - 减法")
        void testSubtract() {
            Object result = BuiltinFunctions.Math.SUBTRACT.apply(context, new Object[]{10, 5});
            assertThat((Double) result).isEqualTo(5.0);
        }
        
        @Test
        @DisplayName("Multiply - 乘法")
        void testMultiply() {
            Object result = BuiltinFunctions.Math.MULTIPLY.apply(context, new Object[]{10, 5});
            assertThat((Double) result).isEqualTo(50.0);
        }
        
        @Test
        @DisplayName("Divide - 除法")
        void testDivide() {
            Object result = BuiltinFunctions.Math.DIVIDE.apply(context, new Object[]{10, 5});
            assertThat((Double) result).isEqualTo(2.0);
        }
        
        @Test
        @DisplayName("Mod - 取模")
        void testMod() {
            Object result = BuiltinFunctions.Math.MOD.apply(context, new Object[]{10, 3});
            assertThat((Double) result).isEqualTo(1.0);
        }
        
        @Test
        @DisplayName("Max - 最大值")
        void testMax() {
            Object result = BuiltinFunctions.Math.MAX.apply(context, new Object[]{10, 5});
            assertThat((Double) result).isEqualTo(10.0);
        }
        
        @Test
        @DisplayName("Min - 最小值")
        void testMin() {
            Object result = BuiltinFunctions.Math.MIN.apply(context, new Object[]{10, 5});
            assertThat((Double) result).isEqualTo(5.0);
        }
        
        @Test
        @DisplayName("Math - 参数类型错误")
        void testMath_InvalidType() {
            assertThatThrownBy(() -> BuiltinFunctions.Math.ADD.apply(context, new Object[]{"10", 5}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Number");
        }
    }
    
    @Nested
    @DisplayName("函数注册表")
    class FunctionRegistry {
        
        @Test
        @DisplayName("getAllFunctions - 返回所有注册的函数")
        void testGetAllFunctions() {
            Map<String, com.dtc.framework.expression.dsl.Function> functions = BuiltinFunctions.getAllFunctions();
            
            assertThat(functions).isNotEmpty();
            assertThat(functions).containsKey("And");
            assertThat(functions).containsKey("Or");
            assertThat(functions).containsKey("Not");
            assertThat(functions).containsKey("Compare.ge");
            assertThat(functions).containsKey("Compare.gt");
            assertThat(functions).containsKey("Exists");
            assertThat(functions).containsKey("NotEmpty");
            assertThat(functions).containsKey("StartsWith");
            assertThat(functions).containsKey("If");
            assertThat(functions).containsKey("Add");
        }
        
        @Test
        @DisplayName("getAllFunctions - 函数实例正确")
        void testGetAllFunctions_Instances() {
            Map<String, com.dtc.framework.expression.dsl.Function> functions = BuiltinFunctions.getAllFunctions();
            
            assertThat(functions.get("And")).isSameAs(BuiltinFunctions.AND);
            assertThat(functions.get("Compare.ge")).isSameAs(BuiltinFunctions.Compare.GE);
            assertThat(functions.get("Exists")).isSameAs(BuiltinFunctions.EXISTS);
        }
    }
}
