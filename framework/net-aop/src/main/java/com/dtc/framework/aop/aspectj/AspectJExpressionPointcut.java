package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.aspectj.weaver.tools.PointcutExpression;
import org.aspectj.weaver.tools.PointcutParser;
import org.aspectj.weaver.tools.PointcutPrimitive;

import com.dtc.framework.aop.ClassFilter;
import com.dtc.framework.aop.MethodMatcher;
import com.dtc.framework.aop.Pointcut;

/**
 * AspectJ 表达式切点实现
 * 
 * 支持的主要切点原语：
 * - execution: 方法执行切点（主要使用）
 * - within: 类型匹配
 * - this: 代理对象匹配
 * - target: 目标对象匹配
 * - args: 参数匹配
 * - @annotation: 注解匹配
 * - @within: 类级别注解匹配
 * - @args: 参数注解匹配
 * - @target: 目标对象注解匹配
 * 
 * 扩展支持的原语（Spring AOP 不支持，但我们提供）：
 * - call: 方法调用切点（编译期织入）
 * - get: 字段读取切点（编译期织入）
 * - set: 字段写入切点（编译期织入）
 * 
 * 注意：call、get、set 原语需要编译期织入支持，运行时 AOP 可能无法完全支持
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AspectJExpressionPointcut implements Pointcut, ClassFilter, MethodMatcher {
    private static final Set<PointcutPrimitive> SUPPORTED_PRIMITIVES = new HashSet<>();
    static {
        // 标准原语（Spring AOP 支持）
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.EXECUTION);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.ARGS);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.REFERENCE);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.THIS);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.TARGET);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.WITHIN);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.AT_ANNOTATION);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.AT_WITHIN);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.AT_ARGS);
        SUPPORTED_PRIMITIVES.add(PointcutPrimitive.AT_TARGET);
        
        // 扩展原语（需要编译期织入支持）
        // 注意：这些原语在运行时 AOP 中可能无法完全支持
        // 但对于编译期 AOP 是有用的
        try {
            SUPPORTED_PRIMITIVES.add(PointcutPrimitive.CALL);
        } catch (Exception e) {
            // CALL 原语可能不存在，忽略
        }
        try {
            SUPPORTED_PRIMITIVES.add(PointcutPrimitive.GET);
        } catch (Exception e) {
            // GET 原语可能不存在，忽略
        }
        try {
            SUPPORTED_PRIMITIVES.add(PointcutPrimitive.SET);
        } catch (Exception e) {
            // SET 原语可能不存在，忽略
        }
    }

    private final PointcutParser pointcutParser;
    private PointcutExpression pointcutExpression;
    private String expression;
    
    // 切点匹配缓存
    private final java.util.Map<String, Boolean> classMatchCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, Boolean> methodMatchCache = new java.util.concurrent.ConcurrentHashMap<>();

    public AspectJExpressionPointcut() {
        this.pointcutParser = PointcutParser.getPointcutParserSupportingSpecifiedPrimitivesAndUsingContextClassloaderForResolution(SUPPORTED_PRIMITIVES);
    }

    public void setExpression(String expression) {
        this.expression = expression;
        this.pointcutExpression = pointcutParser.parsePointcutExpression(expression);
    }

    @Override
    public ClassFilter getClassFilter() {
        return this;
    }

    @Override
    public MethodMatcher getMethodMatcher() {
        return this;
    }

    @Override
    public boolean matches(Class<?> clazz) {
        if (pointcutExpression == null) {
            return false;
        }
        
        // 使用缓存
        String cacheKey = clazz.getName();
        Boolean cached = classMatchCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        try {
            boolean matches = pointcutExpression.couldMatchJoinPointsInType(clazz);
            classMatchCache.put(cacheKey, matches);
            return matches;
        } catch (Exception e) {
            // 如果解析失败，返回 false
            classMatchCache.put(cacheKey, false);
            return false;
        }
    }

    @Override
    public boolean matches(Method method, Class<?> targetClass) {
        if (pointcutExpression == null) {
            return false;
        }
        
        // 使用缓存
        String cacheKey = targetClass.getName() + "#" + method.getName() + 
                         java.util.Arrays.toString(method.getParameterTypes());
        Boolean cached = methodMatchCache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        try {
            boolean matches = pointcutExpression.matchesMethodExecution(method).alwaysMatches();
            methodMatchCache.put(cacheKey, matches);
            return matches;
        } catch (Exception e) {
            // 如果解析失败，返回 false
            methodMatchCache.put(cacheKey, false);
            return false;
        }
    }
    
    /**
     * 创建连接点匹配信息
     * 
     * @param method 目标方法
     * @param targetClass 目标类
     * @param arguments 方法参数
     * @return 连接点匹配信息
     */
    public JoinPointMatch createJoinPointMatch(Method method, Class<?> targetClass, Object[] arguments) {
        // 提取参数绑定
        Map<String, Integer> bindings = PointcutParameterBinding.extractParameterBindings(expression);
        Map<String, Object> parameterBindings = PointcutParameterBinding.bindParameters(
            method, arguments, bindings);
        
        return new SimpleJoinPointMatch(expression, method, targetClass, parameterBindings);
    }
    
    /**
     * 清除缓存
     */
    public void clearCache() {
        classMatchCache.clear();
        methodMatchCache.clear();
    }
    
    /**
     * 获取切点表达式
     * 
     * @return 切点表达式字符串
     */
    public String getExpression() {
        return expression;
    }
    
    /**
     * 获取底层 AspectJ PointcutExpression
     * 
     * @return PointcutExpression 对象
     */
    public PointcutExpression getPointcutExpression() {
        return pointcutExpression;
    }
    
    /**
     * 检查是否支持指定的切点原语
     * 
     * @param primitive 切点原语
     * @return 是否支持
     */
    public static boolean isPrimitiveSupported(PointcutPrimitive primitive) {
        return SUPPORTED_PRIMITIVES.contains(primitive);
    }
    
    /**
     * 获取所有支持的原语
     * 
     * @return 支持的原语集合
     */
    public static Set<PointcutPrimitive> getSupportedPrimitives() {
        return new HashSet<>(SUPPORTED_PRIMITIVES);
    }
}

