package com.dtc.framework.beans.annotation;

import java.lang.reflect.AnnotatedElement;

import com.dtc.framework.beans.context.ConditionContext;

/**
 * 通用条件接口（与 {@link Conditional} 配合）。
 */
public interface Condition {

    boolean matches(ConditionContext context, AnnotatedElement metadata);
}
