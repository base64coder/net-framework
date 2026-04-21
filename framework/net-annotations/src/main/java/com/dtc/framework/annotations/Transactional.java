package com.dtc.framework.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Transactional {

    Propagation propagation() default Propagation.REQUIRED;

    boolean readOnly() default false;

    int timeout() default -1;

    Class<? extends Throwable>[] rollbackFor() default {};

    Class<? extends Throwable>[] noRollbackFor() default {};

    enum Propagation {
        REQUIRED,
        REQUIRES_NEW,
        MANDATORY
    }
}

