package com.dtc.framework.expression.dsl;

import com.dtc.framework.beans.core.expression.EvaluationContext;

/**
 * 谓词接口
 * 
 * 表示一个返回布尔值的规则
 * 用于条件判断
 * 
 * 示例：
 * - `And(Exists(user), Compare.ge(user.age, 18))`
 * - `NotEmpty(list)`
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@FunctionalInterface
public interface Predicate extends Rule {
    
    /**
     * 评估谓词
     * 
     * @param context 评估上下文
     * @return 布尔值
     */
    boolean test(EvaluationContext context);
    
    @Override
    default Object evaluate(EvaluationContext context) {
        return test(context);
    }
    
    /**
     * 逻辑与
     */
    default Predicate and(Predicate other) {
        return ctx -> this.test(ctx) && other.test(ctx);
    }
    
    /**
     * 逻辑或
     */
    default Predicate or(Predicate other) {
        return ctx -> this.test(ctx) || other.test(ctx);
    }
    
    /**
     * 逻辑非
     */
    default Predicate negate() {
        return ctx -> !this.test(ctx);
    }
}
