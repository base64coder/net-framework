package com.dtc.framework.expression.dsl.functions;

import java.util.Collection;
import java.util.Map;

import com.dtc.framework.beans.core.expression.EvaluationContext;
import com.dtc.framework.expression.dsl.Function;
import com.dtc.framework.expression.dsl.Predicate;
import com.dtc.framework.expression.dsl.Rule;

/**
 * 内置函数库
 * 
 * 提供所有允许使用的函数
 * 这些函数在编译期会被验证，运行时直接调用
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class BuiltinFunctions {
    
    // ========== 逻辑运算 ==========
    
    /**
     * 逻辑与
     * And(a, b) - 返回 a && b
     */
    public static final Function AND = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length < 2) {
                throw new IllegalArgumentException("And requires at least 2 arguments");
            }
            boolean result = true;
            for (Object arg : args) {
                if (arg instanceof Rule) {
                    Object value = ((Rule) arg).evaluate(context);
                    if (!(value instanceof Boolean)) {
                        throw new IllegalArgumentException("And arguments must be boolean");
                    }
                    result = result && (Boolean) value;
                } else if (arg instanceof Boolean) {
                    result = result && (Boolean) arg;
                } else {
                    throw new IllegalArgumentException("And arguments must be boolean or Rule");
                }
            }
            return result;
        }
        
        @Override
        public int getArity() {
            return -1; // 可变参数
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    /**
     * 逻辑或
     * Or(a, b) - 返回 a || b
     */
    public static final Function OR = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length < 2) {
                throw new IllegalArgumentException("Or requires at least 2 arguments");
            }
            boolean result = false;
            for (Object arg : args) {
                if (arg instanceof Rule) {
                    Object value = ((Rule) arg).evaluate(context);
                    if (!(value instanceof Boolean)) {
                        throw new IllegalArgumentException("Or arguments must be boolean");
                    }
                    result = result || (Boolean) value;
                } else if (arg instanceof Boolean) {
                    result = result || (Boolean) arg;
                } else {
                    throw new IllegalArgumentException("Or arguments must be boolean or Rule");
                }
            }
            return result;
        }
        
        @Override
        public int getArity() {
            return -1;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    /**
     * 逻辑非
     * Not(a) - 返回 !a
     */
    public static final Function NOT = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 1) {
                throw new IllegalArgumentException("Not requires exactly 1 argument");
            }
            Object arg = args[0];
            boolean value;
            if (arg instanceof Rule) {
                Object result = ((Rule) arg).evaluate(context);
                if (!(result instanceof Boolean)) {
                    throw new IllegalArgumentException("Not argument must be boolean");
                }
                value = (Boolean) result;
            } else if (arg instanceof Boolean) {
                value = (Boolean) arg;
            } else {
                throw new IllegalArgumentException("Not argument must be boolean or Rule");
            }
            return !value;
        }
        
        @Override
        public int getArity() {
            return 1;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    // ========== 比较运算 ==========
    
    /**
     * 比较函数工厂
     */
    public static class Compare {
        
        /**
         * 大于
         * Compare.ge(a, b) - 返回 a >= b
         */
        public static final Function GE = createCompareFunction((a, b) -> {
            if (a instanceof Number && b instanceof Number) {
                return ((Number) a).doubleValue() >= ((Number) b).doubleValue();
            }
            throw new IllegalArgumentException("Compare.ge requires Number arguments");
        });
        
        /**
         * 大于等于
         * Compare.gt(a, b) - 返回 a > b
         */
        public static final Function GT = createCompareFunction((a, b) -> {
            if (a instanceof Number && b instanceof Number) {
                return ((Number) a).doubleValue() > ((Number) b).doubleValue();
            }
            throw new IllegalArgumentException("Compare.gt requires Number arguments");
        });
        
        /**
         * 小于等于
         * Compare.le(a, b) - 返回 a <= b
         */
        public static final Function LE = createCompareFunction((a, b) -> {
            if (a instanceof Number && b instanceof Number) {
                return ((Number) a).doubleValue() <= ((Number) b).doubleValue();
            }
            throw new IllegalArgumentException("Compare.le requires Number arguments");
        });
        
        /**
         * 小于
         * Compare.lt(a, b) - 返回 a < b
         */
        public static final Function LT = createCompareFunction((a, b) -> {
            if (a instanceof Number && b instanceof Number) {
                return ((Number) a).doubleValue() < ((Number) b).doubleValue();
            }
            throw new IllegalArgumentException("Compare.lt requires Number arguments");
        });
        
        /**
         * 等于
         * Compare.eq(a, b) - 返回 a == b
         */
        public static final Function EQ = createCompareFunction((a, b) -> {
            if (a == null) {
                return b == null;
            }
            return a.equals(b);
        });
        
        /**
         * 不等于
         * Compare.ne(a, b) - 返回 a != b
         */
        public static final Function NE = createCompareFunction((a, b) -> {
            if (a == null) {
                return b != null;
            }
            return !a.equals(b);
        });
        
        private static Function createCompareFunction(java.util.function.BiFunction<Object, Object, Boolean> comparator) {
            return new Function() {
                @Override
                public Object apply(EvaluationContext context, Object[] args) {
                    if (args.length != 2) {
                        throw new IllegalArgumentException("Compare function requires exactly 2 arguments");
                    }
                    Object a = evaluateArg(args[0], context);
                    Object b = evaluateArg(args[1], context);
                    return comparator.apply(a, b);
                }
                
                @Override
                public int getArity() {
                    return 2;
                }
                
                @Override
                public Class<?> getReturnType() {
                    return Boolean.class;
                }
            };
        }
        
        private static Object evaluateArg(Object arg, EvaluationContext context) {
            if (arg instanceof Rule) {
                return ((Rule) arg).evaluate(context);
            }
            return arg;
        }
    }
    
    // ========== 存在性判断 ==========
    
    /**
     * 存在性判断
     * Exists(x) - 返回 x != null
     */
    public static final Function EXISTS = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 1) {
                throw new IllegalArgumentException("Exists requires exactly 1 argument");
            }
            Object arg = args[0];
            if (arg instanceof Rule) {
                Object value = ((Rule) arg).evaluate(context);
                return value != null;
            }
            return arg != null;
        }
        
        @Override
        public int getArity() {
            return 1;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    // ========== 集合判断 ==========
    
    /**
     * 非空判断
     * NotEmpty(collection) - 返回 collection.size() > 0
     */
    public static final Function NOT_EMPTY = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 1) {
                throw new IllegalArgumentException("NotEmpty requires exactly 1 argument");
            }
            Object arg = args[0];
            if (arg instanceof Rule) {
                arg = ((Rule) arg).evaluate(context);
            }
            if (arg == null) {
                return false;
            }
            if (arg instanceof Collection) {
                return !((Collection<?>) arg).isEmpty();
            }
            if (arg instanceof Map) {
                return !((Map<?, ?>) arg).isEmpty();
            }
            if (arg instanceof String) {
                return !((String) arg).isEmpty();
            }
            if (arg.getClass().isArray()) {
                return java.lang.reflect.Array.getLength(arg) > 0;
            }
            throw new IllegalArgumentException("NotEmpty requires Collection, Map, String, or Array");
        }
        
        @Override
        public int getArity() {
            return 1;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    /**
     * 空判断
     * IsEmpty(collection) - 返回 collection.size() == 0
     */
    public static final Function IS_EMPTY = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 1) {
                throw new IllegalArgumentException("IsEmpty requires exactly 1 argument");
            }
            Object arg = args[0];
            if (arg instanceof Rule) {
                arg = ((Rule) arg).evaluate(context);
            }
            if (arg == null) {
                return true;
            }
            if (arg instanceof Collection) {
                return ((Collection<?>) arg).isEmpty();
            }
            if (arg instanceof Map) {
                return ((Map<?, ?>) arg).isEmpty();
            }
            if (arg instanceof String) {
                return ((String) arg).isEmpty();
            }
            if (arg.getClass().isArray()) {
                return java.lang.reflect.Array.getLength(arg) == 0;
            }
            throw new IllegalArgumentException("IsEmpty requires Collection, Map, String, or Array");
        }
        
        @Override
        public int getArity() {
            return 1;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Boolean.class;
        }
    };
    
    // ========== 字符串操作 ==========
    
    /**
     * 字符串操作函数工厂
     */
    public static class StringOps {
        
        /**
         * 以指定前缀开始
         * StartsWith(str, prefix) - 返回 str.startsWith(prefix)
         */
        public static final Function STARTS_WITH = createStringFunction((str, arg) -> {
            if (arg instanceof String) {
                return str.startsWith((String) arg);
            }
            throw new IllegalArgumentException("StartsWith second argument must be String");
        });
        
        /**
         * 以指定后缀结束
         * EndsWith(str, suffix) - 返回 str.endsWith(suffix)
         */
        public static final Function ENDS_WITH = createStringFunction((str, arg) -> {
            if (arg instanceof String) {
                return str.endsWith((String) arg);
            }
            throw new IllegalArgumentException("EndsWith second argument must be String");
        });
        
        /**
         * 包含子字符串
         * Contains(str, substr) - 返回 str.contains(substr)
         */
        public static final Function CONTAINS = createStringFunction((str, arg) -> {
            if (arg instanceof String) {
                return str.contains((String) arg);
            }
            throw new IllegalArgumentException("Contains second argument must be String");
        });
        
        private static Function createStringFunction(java.util.function.BiFunction<String, Object, Boolean> operation) {
            return new Function() {
                @Override
                public Object apply(EvaluationContext context, Object[] args) {
                    if (args.length != 2) {
                        throw new IllegalArgumentException("String function requires exactly 2 arguments");
                    }
                    Object strArg = evaluateArg(args[0], context);
                    if (!(strArg instanceof String)) {
                        throw new IllegalArgumentException("String function first argument must be String");
                    }
                    String str = (String) strArg;
                    Object secondArg = evaluateArg(args[1], context);
                    return operation.apply(str, secondArg);
                }
                
                @Override
                public int getArity() {
                    return 2;
                }
                
                @Override
                public Class<?> getReturnType() {
                    return Boolean.class;
                }
            };
        }
        
        private static Object evaluateArg(Object arg, EvaluationContext context) {
            if (arg instanceof Rule) {
                return ((Rule) arg).evaluate(context);
            }
            return arg;
        }
    }
    
    // ========== 条件表达式 ==========
    
    /**
     * 三元表达式
     * If(condition, trueValue, falseValue) - 返回 condition ? trueValue : falseValue
     */
    public static final Function IF = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length != 3) {
                throw new IllegalArgumentException("If requires exactly 3 arguments");
            }
            Object condition = evaluateArg(args[0], context);
            if (!(condition instanceof Boolean)) {
                throw new IllegalArgumentException("If first argument must be boolean");
            }
            if ((Boolean) condition) {
                return evaluateArg(args[1], context);
            } else {
                return evaluateArg(args[2], context);
            }
        }
        
        @Override
        public int getArity() {
            return 3;
        }
        
        @Override
        public Class<?> getReturnType() {
            return Object.class;
        }
        
        private Object evaluateArg(Object arg, EvaluationContext context) {
            if (arg instanceof Rule) {
                return ((Rule) arg).evaluate(context);
            }
            return arg;
        }
    };
    
    // ========== 数学运算 ==========
    
    /**
     * 数学运算函数工厂
     */
    public static class Math {
        
        /**
         * 加法
         * Add(a, b) - 返回 a + b
         */
        public static final Function ADD = createMathFunction((a, b) -> a + b);
        
        /**
         * 减法
         * Subtract(a, b) - 返回 a - b
         */
        public static final Function SUBTRACT = createMathFunction((a, b) -> a - b);
        
        /**
         * 乘法
         * Multiply(a, b) - 返回 a * b
         */
        public static final Function MULTIPLY = createMathFunction((a, b) -> a * b);
        
        /**
         * 除法
         * Divide(a, b) - 返回 a / b
         */
        public static final Function DIVIDE = createMathFunction((a, b) -> a / b);
        
        /**
         * 取模
         * Mod(a, b) - 返回 a % b
         */
        public static final Function MOD = createMathFunction((a, b) -> a % b);
        
        /**
         * 最大值
         * Max(a, b) - 返回 max(a, b)
         */
        public static final Function MAX = createMathFunction((a, b) -> java.lang.Math.max(a, b));
        
        /**
         * 最小值
         * Min(a, b) - 返回 min(a, b)
         */
        public static final Function MIN = createMathFunction((a, b) -> java.lang.Math.min(a, b));
        
        private static Function createMathFunction(java.util.function.BiFunction<Double, Double, Double> operation) {
            return new Function() {
                @Override
                public Object apply(EvaluationContext context, Object[] args) {
                    if (args.length != 2) {
                        throw new IllegalArgumentException("Math function requires exactly 2 arguments");
                    }
                    Object a = evaluateArg(args[0], context);
                    Object b = evaluateArg(args[1], context);
                    if (!(a instanceof Number) || !(b instanceof Number)) {
                        throw new IllegalArgumentException("Math function requires Number arguments");
                    }
                    double aVal = ((Number) a).doubleValue();
                    double bVal = ((Number) b).doubleValue();
                    return operation.apply(aVal, bVal);
                }
                
                @Override
                public int getArity() {
                    return 2;
                }
                
                @Override
                public Class<?> getReturnType() {
                    return Double.class;
                }
            };
        }
        
        private static Object evaluateArg(Object arg, EvaluationContext context) {
            if (arg instanceof Rule) {
                return ((Rule) arg).evaluate(context);
            }
            return arg;
        }
    }
    
    // ========== 配置属性访问 ==========
    
    /**
     * 获取配置属性值
     * GetProperty(key) - 从配置中获取属性值
     * GetProperty(key, defaultValue) - 获取属性值，如果不存在返回默认值
     */
    public static final Function GET_PROPERTY = new Function() {
        @Override
        public Object apply(EvaluationContext context, Object[] args) {
            if (args.length < 1 || args.length > 2) {
                throw new IllegalArgumentException("GetProperty requires 1 or 2 arguments");
            }
            
            Object keyArg = evaluateArg(args[0], context);
            if (!(keyArg instanceof String)) {
                throw new IllegalArgumentException("GetProperty first argument must be String");
            }
            String key = (String) keyArg;
            
            // 尝试从评估上下文获取 StringValueResolver
            String value = null;
            if (context instanceof com.dtc.framework.expression.dsl.support.SimpleEvaluationContext) {
                com.dtc.framework.expression.dsl.support.SimpleEvaluationContext simpleContext = 
                    (com.dtc.framework.expression.dsl.support.SimpleEvaluationContext) context;
                value = simpleContext.resolveProperty(key);
            }
            
            // 如果未找到且提供了默认值，返回默认值
            if (value == null && args.length == 2) {
                Object defaultValue = evaluateArg(args[1], context);
                return defaultValue != null ? defaultValue.toString() : null;
            }
            
            return value;
        }
        
        @Override
        public int getArity() {
            return -1; // 1 或 2 个参数
        }
        
        @Override
        public Class<?> getReturnType() {
            return String.class;
        }
        
        private Object evaluateArg(Object arg, EvaluationContext context) {
            if (arg instanceof Rule) {
                return ((Rule) arg).evaluate(context);
            }
            return arg;
        }
    };
    
    // ========== 规则引擎函数 ==========
    
    /**
     * 规则引擎函数工厂
     */
    public static class RuleEngine {
        
        /**
         * 全部匹配
         * All(rule1, rule2, ...) - 所有规则都为 true 时返回 true
         */
        public static final Function ALL = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length == 0) {
                    return true; // 空规则集视为全部匹配
                }
                for (Object arg : args) {
                    boolean result;
                    if (arg instanceof Rule) {
                        Object value = ((Rule) arg).evaluate(context);
                        if (!(value instanceof Boolean)) {
                            throw new IllegalArgumentException("All arguments must be boolean or Rule");
                        }
                        result = (Boolean) value;
                    } else if (arg instanceof Boolean) {
                        result = (Boolean) arg;
                    } else {
                        throw new IllegalArgumentException("All arguments must be boolean or Rule");
                    }
                    if (!result) {
                        return false;
                    }
                }
                return true;
            }
            
            @Override
            public int getArity() {
                return -1;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
        };
        
        /**
         * 任意匹配
         * Any(rule1, rule2, ...) - 任意规则为 true 时返回 true
         */
        public static final Function ANY = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length == 0) {
                    return false; // 空规则集视为无匹配
                }
                for (Object arg : args) {
                    boolean result;
                    if (arg instanceof Rule) {
                        Object value = ((Rule) arg).evaluate(context);
                        if (!(value instanceof Boolean)) {
                            throw new IllegalArgumentException("Any arguments must be boolean or Rule");
                        }
                        result = (Boolean) value;
                    } else if (arg instanceof Boolean) {
                        result = (Boolean) arg;
                    } else {
                        throw new IllegalArgumentException("Any arguments must be boolean or Rule");
                    }
                    if (result) {
                        return true;
                    }
                }
                return false;
            }
            
            @Override
            public int getArity() {
                return -1;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
        };
        
        /**
         * 全部不匹配
         * None(rule1, rule2, ...) - 所有规则都为 false 时返回 true
         */
        public static final Function NONE = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length == 0) {
                    return true; // 空规则集视为全部不匹配
                }
                for (Object arg : args) {
                    boolean result;
                    if (arg instanceof Rule) {
                        Object value = ((Rule) arg).evaluate(context);
                        if (!(value instanceof Boolean)) {
                            throw new IllegalArgumentException("None arguments must be boolean or Rule");
                        }
                        result = (Boolean) value;
                    } else if (arg instanceof Boolean) {
                        result = (Boolean) arg;
                    } else {
                        throw new IllegalArgumentException("None arguments must be boolean or Rule");
                    }
                    if (result) {
                        return false;
                    }
                }
                return true;
            }
            
            @Override
            public int getArity() {
                return -1;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
        };
        
        /**
         * 计数
         * Count(collection) - 返回集合元素数量
         */
        public static final Function COUNT = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length != 1) {
                    throw new IllegalArgumentException("Count requires exactly 1 argument");
                }
                Object arg = evaluateArg(args[0], context);
                if (arg == null) {
                    return 0;
                }
                if (arg instanceof Collection) {
                    return ((Collection<?>) arg).size();
                }
                if (arg instanceof Map) {
                    return ((Map<?, ?>) arg).size();
                }
                if (arg instanceof String) {
                    return ((String) arg).length();
                }
                if (arg.getClass().isArray()) {
                    return java.lang.reflect.Array.getLength(arg);
                }
                throw new IllegalArgumentException("Count requires Collection, Map, String, or Array");
            }
            
            @Override
            public int getArity() {
                return 1;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Integer.class;
            }
            
            private Object evaluateArg(Object arg, EvaluationContext context) {
                if (arg instanceof Rule) {
                    return ((Rule) arg).evaluate(context);
                }
                return arg;
            }
        };
        
        /**
         * 大小（Count 的别名）
         * Size(collection) - 返回集合元素数量
         */
        public static final Function SIZE = COUNT;
        
        /**
         * 包含判断
         * In(value, collection) - 判断值是否在集合中
         */
        public static final Function IN = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length != 2) {
                    throw new IllegalArgumentException("In requires exactly 2 arguments");
                }
                Object value = evaluateArg(args[0], context);
                Object collection = evaluateArg(args[1], context);
                
                if (collection == null) {
                    return false;
                }
                if (collection instanceof Collection) {
                    return ((Collection<?>) collection).contains(value);
                }
                if (collection instanceof Map) {
                    return ((Map<?, ?>) collection).containsKey(value);
                }
                if (collection instanceof String && value instanceof String) {
                    return ((String) collection).contains((String) value);
                }
                if (collection.getClass().isArray()) {
                    int length = java.lang.reflect.Array.getLength(collection);
                    for (int i = 0; i < length; i++) {
                        Object element = java.lang.reflect.Array.get(collection, i);
                        if (value == null ? element == null : value.equals(element)) {
                            return true;
                        }
                    }
                    return false;
                }
                throw new IllegalArgumentException("In second argument must be Collection, Map, String, or Array");
            }
            
            @Override
            public int getArity() {
                return 2;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
            
            private Object evaluateArg(Object arg, EvaluationContext context) {
                if (arg instanceof Rule) {
                    return ((Rule) arg).evaluate(context);
                }
                return arg;
            }
        };
        
        /**
         * 范围判断
         * Between(value, min, max) - 判断值是否在 [min, max] 范围内
         */
        public static final Function BETWEEN = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length != 3) {
                    throw new IllegalArgumentException("Between requires exactly 3 arguments");
                }
                Object value = evaluateArg(args[0], context);
                Object min = evaluateArg(args[1], context);
                Object max = evaluateArg(args[2], context);
                
                if (!(value instanceof Number) || !(min instanceof Number) || !(max instanceof Number)) {
                    throw new IllegalArgumentException("Between requires Number arguments");
                }
                
                double valueNum = ((Number) value).doubleValue();
                double minNum = ((Number) min).doubleValue();
                double maxNum = ((Number) max).doubleValue();
                
                return valueNum >= minNum && valueNum <= maxNum;
            }
            
            @Override
            public int getArity() {
                return 3;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
            
            private Object evaluateArg(Object arg, EvaluationContext context) {
                if (arg instanceof Rule) {
                    return ((Rule) arg).evaluate(context);
                }
                return arg;
            }
        };
        
        /**
         * 正则匹配
         * Match(str, pattern) - 判断字符串是否匹配正则表达式
         */
        public static final Function MATCH = new Function() {
            @Override
            public Object apply(EvaluationContext context, Object[] args) {
                if (args.length != 2) {
                    throw new IllegalArgumentException("Match requires exactly 2 arguments");
                }
                Object strArg = evaluateArg(args[0], context);
                Object patternArg = evaluateArg(args[1], context);
                
                if (!(strArg instanceof String) || !(patternArg instanceof String)) {
                    throw new IllegalArgumentException("Match requires String arguments");
                }
                
                String str = (String) strArg;
                String pattern = (String) patternArg;
                
                try {
                    return java.util.regex.Pattern.matches(pattern, str);
                } catch (java.util.regex.PatternSyntaxException e) {
                    throw new IllegalArgumentException("Invalid regex pattern: " + pattern, e);
                }
            }
            
            @Override
            public int getArity() {
                return 2;
            }
            
            @Override
            public Class<?> getReturnType() {
                return Boolean.class;
            }
            
            private Object evaluateArg(Object arg, EvaluationContext context) {
                if (arg instanceof Rule) {
                    return ((Rule) arg).evaluate(context);
                }
                return arg;
            }
        };
    }
    
    // ========== 函数注册表 ==========
    
    /**
     * 获取所有注册的函数
     */
    public static java.util.Map<String, Function> getAllFunctions() {
        java.util.Map<String, Function> functions = new java.util.HashMap<>();
        
        // 逻辑运算
        functions.put("And", AND);
        functions.put("Or", OR);
        functions.put("Not", NOT);
        
        // 比较运算（支持嵌套调用格式）
        functions.put("Compare.ge", Compare.GE);
        functions.put("Compare.gt", Compare.GT);
        functions.put("Compare.le", Compare.LE);
        functions.put("Compare.lt", Compare.LT);
        functions.put("Compare.eq", Compare.EQ);
        functions.put("Compare.ne", Compare.NE);
        
        // 也支持简写格式（可选）
        functions.put("Ge", Compare.GE);
        functions.put("Gt", Compare.GT);
        functions.put("Le", Compare.LE);
        functions.put("Lt", Compare.LT);
        functions.put("Eq", Compare.EQ);
        functions.put("Ne", Compare.NE);
        
        // 存在性判断
        functions.put("Exists", EXISTS);
        
        // 集合判断
        functions.put("NotEmpty", NOT_EMPTY);
        functions.put("IsEmpty", IS_EMPTY);
        
        // 字符串操作（支持嵌套调用格式）
        functions.put("StartsWith", StringOps.STARTS_WITH);
        functions.put("StringOps.StartsWith", StringOps.STARTS_WITH);
        functions.put("EndsWith", StringOps.ENDS_WITH);
        functions.put("StringOps.EndsWith", StringOps.ENDS_WITH);
        functions.put("Contains", StringOps.CONTAINS);
        functions.put("StringOps.Contains", StringOps.CONTAINS);
        
        // 条件表达式
        functions.put("If", IF);
        
        // 数学运算
        functions.put("Add", Math.ADD);
        functions.put("Subtract", Math.SUBTRACT);
        functions.put("Multiply", Math.MULTIPLY);
        functions.put("Divide", Math.DIVIDE);
        functions.put("Mod", Math.MOD);
        functions.put("Max", Math.MAX);
        functions.put("Min", Math.MIN);
        
        // 配置属性访问
        functions.put("GetProperty", GET_PROPERTY);
        
        // 规则引擎函数
        functions.put("All", RuleEngine.ALL);
        functions.put("Any", RuleEngine.ANY);
        functions.put("None", RuleEngine.NONE);
        functions.put("Count", RuleEngine.COUNT);
        functions.put("Size", RuleEngine.SIZE);
        functions.put("In", RuleEngine.IN);
        functions.put("Between", RuleEngine.BETWEEN);
        functions.put("Match", RuleEngine.MATCH);
        
        return functions;
    }
}
