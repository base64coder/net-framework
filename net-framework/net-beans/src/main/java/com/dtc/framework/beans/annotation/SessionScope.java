package com.dtc.framework.beans.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Session Scope 注解
 * 标识 Bean 在 HTTP 会话范围内共享
 * 
 * 使用示例：
 * <pre class="code">
 * &#064;Component
 * &#064;SessionScope
 * public class SessionScopedBean {
 *     // ...
 * }
 * </pre>
 * 
 * 参考 Spring Framework 的 @SessionScope 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Scope("session")
public @interface SessionScope {
    
    /**
     * Scope 代理模式
     * 
     * @return 代理模式（默认使用 TARGET_CLASS）
     */
    ScopedProxyMode proxyMode() default ScopedProxyMode.TARGET_CLASS;
}
