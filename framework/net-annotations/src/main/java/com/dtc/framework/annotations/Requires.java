package com.dtc.framework.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Repeatable(Requires.List.class)
public @interface Requires {

    String property() default "";

    String value() default "";

    boolean matchIfMissing() default false;

    String missingProperty() default "";

    Class<?>[] beans() default {};

    Class<?>[] missingBeans() default {};

    String[] classes() default {};

    String[] missingClasses() default {};

    String[] env() default {};

    @Target({ElementType.TYPE, ElementType.METHOD})
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @interface List {
        Requires[] value();
    }
}

