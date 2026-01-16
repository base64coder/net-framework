package com.dtc.annotations.transaction;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 分布式事务注解
 * 标记该方法需要参与分布式事务（跨服务、跨数据库）
 * 
 * 使用场景：
 * - 跨服务调用需要事务一致性
 * - 跨数据库操作需要事务一致性
 * - 需要强一致性保证的业务场景
 * 
 * 注意：
 * - 如果方法中只有本地数据库操作，框架会自动优化为本地事务
 * - 如果方法中已有全局事务，则自动加入该事务
 * 
 * @see Transactional
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DistributedTransactional {
    /**
     * 事务超时时间（毫秒）
     * 默认 60 秒
     */
    long timeout() default 60000;

    /**
     * 事务传播行为
     * 
     * REQUIRED: 如果当前存在事务，则加入该事务；如果不存在，则创建一个新的全局事务（默认）
     * REQUIRES_NEW: 创建一个新的全局事务，如果当前存在事务，则把当前事务挂起
     */
    Propagation propagation() default Propagation.REQUIRED;

    /**
     * 指定哪些异常类必须导致事务回滚
     */
    Class<? extends Throwable>[] rollbackFor() default {};

    /**
     * 指定哪些异常类名称必须导致事务回滚
     */
    String[] rollbackForClassName() default {};

    /**
     * 指定哪些异常类不应该导致事务回滚
     */
    Class<? extends Throwable>[] noRollbackFor() default {};

    /**
     * 指定哪些异常类名称不应该导致事务回滚
     */
    String[] noRollbackForClassName() default {};

    /**
     * 事务传播行为枚举（分布式事务专用）
     */
    enum Propagation {
        /**
         * 如果当前存在事务，则加入该事务；如果不存在，则创建一个新的全局事务
         */
        REQUIRED,

        /**
         * 创建一个新的全局事务，如果当前存在事务，则把当前事务挂起
         */
        REQUIRES_NEW
    }
}

