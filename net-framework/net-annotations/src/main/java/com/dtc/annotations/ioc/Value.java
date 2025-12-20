package com.dtc.annotations.ioc;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 值注解
 * 用于注入配置值和 DSL 表达式
 * 
 * 支持两种格式：
 * 1. 属性占位符: ${property.name} 或 ${property.name:defaultValue}
 * 2. DSL 表达式: #{FunctionName(arg1, arg2)} - 编译期验证的函数式调用
 * 
 * DSL 表达式特点：
 * - 不接收字符串表达式，只接收函数引用
 * - 禁止方法调用（foo.bar()）
 * - 禁止静态类访问（T(java.lang.Math)）
 * - 所有操作都通过函数式调用实现
 * - 编译期完成全部校验
 * 
 * 示例：
 * ```java
 * // 属性占位符
 * @Value("${app.port:8080}")
 * private int port;
 * 
 * // DSL 表达式（函数式调用）
 * @Value("#{And(Exists(user), Compare.ge(user.age, 18))}")
 * private boolean isAdult;
 * 
 * @Value("#{If(Compare.gt(score, 100), 'excellent', 'good')}")
 * private String rating;
 * ```
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Value {
    
    /**
     * 配置值表达式或 DSL 表达式
     * 
     * 支持的格式：
     * - 属性占位符: ${property.name} 或 ${property.name:defaultValue}
     * - DSL 表达式: #{FunctionName(arg1, arg2)}
     * 
     * DSL 表达式必须是函数调用，例如：
     * - #{And(Exists(user), Compare.ge(user.age, 18))}
     * - #{If(Compare.gt(score, 100), "excellent", "good")}
     * - #{NotEmpty(list)}
     * - #{StartsWith(str, "A")}
     * 
     * @return 表达式字符串
     */
    String value();
}
