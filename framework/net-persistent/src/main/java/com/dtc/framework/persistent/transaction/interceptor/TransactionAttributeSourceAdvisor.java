package com.dtc.framework.persistent.transaction.interceptor;

import com.dtc.framework.persistent.transaction.PlatformTransactionManager;

/**
 * 占位类型：原实现继承 net-aop 的 {@code DefaultPointcutAdvisor} + {@code AnnotationMatchingPointcut}。
 * <p>自研 net-aop 已删除后，不再提供切点顾问实现；请在 Guice 中通过
 * {@code bindInterceptor} 绑定 {@link TransactionInterceptor}（AOP Alliance）。</p>
 * <p>保留 {@link #getTransactionManager()} 便于测试与过渡期代码持有事务管理器引用。</p>
 */
public class TransactionAttributeSourceAdvisor {

    private final PlatformTransactionManager transactionManager;

    public TransactionAttributeSourceAdvisor(PlatformTransactionManager transactionManager) {
        this.transactionManager = transactionManager;
    }

    public PlatformTransactionManager getTransactionManager() {
        return transactionManager;
    }
}
