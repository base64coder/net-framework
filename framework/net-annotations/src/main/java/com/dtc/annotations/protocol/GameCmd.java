package com.dtc.annotations.protocol;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 游戏协议指令路由方法注解（基于 moduleId + cmdId 复合 Opcode 分发）。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface GameCmd {

    /**
     * 模块号（moduleId）。
     */
    int module();

    /**
     * 指令号（cmdId）。
     */
    int cmd();

    /**
     * 指令描述。
     */
    String description() default "";

    /**
     * 是否要求连接已完成 OIDC 鉴权绑定。
     */
    boolean requireAuth() default true;
}
