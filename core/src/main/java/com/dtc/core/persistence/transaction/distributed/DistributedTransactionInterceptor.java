package com.dtc.core.persistence.transaction.distributed;

import java.lang.reflect.Method;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.core.aop.ReflectiveMethodInvocationAdapter;

import jakarta.inject.Inject;

/**
 * 分布式事务拦截器
 * 使用反射加载 aopalliance 接口，避免直接依赖
 */
public class DistributedTransactionInterceptor {

    private static final Logger log = LoggerFactory.getLogger(DistributedTransactionInterceptor.class);

    @Inject
    private GlobalTransactionManager transactionManager;

    /**
     * 调用拦截器（通过反射适配 aopalliance 接口）
     */
    public Object invoke(Object invocation) throws Throwable {
        Method method = ReflectiveMethodInvocationAdapter.getMethod(invocation);
        DistributedTransactional annotation = method.getAnnotation(DistributedTransactional.class);
        if (annotation == null) {
            annotation = method.getDeclaringClass().getAnnotation(DistributedTransactional.class);
        }

        if (annotation == null) {
            return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }

        // 如果已经有全局事务，加入它（简单实现）
        if (TransactionContext.getXID() != null) {
            return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }

        String xid = transactionManager.begin();
        TransactionContext.setXID(xid);
        log.info("Began distributed transaction: {}", xid);

        try {
            Object result = ReflectiveMethodInvocationAdapter.proceed(invocation);
            transactionManager.commit(xid);
            log.info("Committed distributed transaction: {}", xid);
            return result;
        } catch (Throwable t) {
            transactionManager.rollback(xid);
            log.error("Rolled back distributed transaction: {}", xid, t);
            throw t;
        } finally {
            TransactionContext.clear();
        }
    }
}

