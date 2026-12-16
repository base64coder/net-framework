package com.dtc.annotations.protocol;

import com.dtc.annotations.ioc.Component;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 游戏协议路由处理器类注解。
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Component
public @interface GameHandler {

    /**
     * 所属业务模块标识（可选描述名）。
     */
    String module() default "";
}
