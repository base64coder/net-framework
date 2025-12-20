package com.dtc.annotations.transaction;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 事务注解
 * 用于标记需要事务管理的方法或类
 * 
 * 支持混合模式：
 * - 单数据库操作：使用本地事务（高性能）
 * - 在全局事务中：自动参与为分支事务
 * 
 * @see DistributedTransactional
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Transactional {

    /**
     * 是否只读事务
     * 只读事务可能会被路由到从库
     */
    boolean readOnly() default false;

    /**
     * 事务传播行为
     * 
     * REQUIRED: 如果当前存在事务，则加入该事务；如果不存在，则创建一个新的事务（默认）
     * SUPPORTS: 如果当前存在事务，则加入该事务；如果不存在，则以非事务方式执行
     * MANDATORY: 如果当前存在事务，则加入该事务；如果不存在，则抛出异常
     * REQUIRES_NEW: 创建一个新的事务，如果当前存在事务，则把当前事务挂起
     * NOT_SUPPORTED: 以非事务方式执行操作，如果当前存在事务，则把当前事务挂起
     * NEVER: 以非事务方式执行，如果当前存在事务，则抛出异常
     * NESTED: 如果当前存在事务，则创建一个嵌套事务；如果不存在，则创建一个新的事务
     */
    Propagation propagation() default Propagation.REQUIRED;

    /**
     * 事务隔离级别
     */
    Isolation isolation() default Isolation.DEFAULT;

    /**
     * 事务超时时间（秒）
     * -1 表示使用默认超时时间
     */
    int timeout() default -1;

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
     * 事务传播行为枚举
     */
    enum Propagation {
        /**
         * 如果当前存在事务，则加入该事务；如果不存在，则创建一个新的事务
         */
        REQUIRED,

        /**
         * 如果当前存在事务，则加入该事务；如果不存在，则以非事务方式执行
         */
        SUPPORTS,

        /**
         * 如果当前存在事务，则加入该事务；如果不存在，则抛出异常
         */
        MANDATORY,

        /**
         * 创建一个新的事务，如果当前存在事务，则把当前事务挂起
         */
        REQUIRES_NEW,

        /**
         * 以非事务方式执行操作，如果当前存在事务，则把当前事务挂起
         */
        NOT_SUPPORTED,

        /**
         * 以非事务方式执行，如果当前存在事务，则抛出异常
         */
        NEVER,

        /**
         * 如果当前存在事务，则创建一个嵌套事务；如果不存在，则创建一个新的事务
         */
        NESTED
    }

    /**
     * 事务隔离级别枚举
     */
    enum Isolation {
        /**
         * 使用数据库默认隔离级别
         */
        DEFAULT,

        /**
         * 读未提交
         */
        READ_UNCOMMITTED,

        /**
         * 读已提交
         */
        READ_COMMITTED,

        /**
         * 可重复读
         */
        REPEATABLE_READ,

        /**
         * 串行化
         */
        SERIALIZABLE
    }
}

