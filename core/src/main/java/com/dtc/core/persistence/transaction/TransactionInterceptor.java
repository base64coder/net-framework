package com.dtc.core.persistence.transaction;

import java.lang.reflect.Method;
import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.transaction.Transactional;
import com.dtc.core.aop.ReflectiveMethodInvocationAdapter;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.datasource.DataSourceContext;

import jakarta.inject.Inject;

/**
 * 事务拦截器
 * 处理 @Transactional 注解，管理事务和数据源路由
 * 使用反射加载 aopalliance 接口，避免直接依赖
 */
public class TransactionInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TransactionInterceptor.class);

    @Inject
    private DataSourceProvider dataSourceProvider;

    /**
     * 调用拦截器（通过反射适配 aopalliance 接口）
     */
    public Object invoke(Object invocation) throws Throwable {
        Method method = ReflectiveMethodInvocationAdapter.getMethod(invocation);
        Transactional transactional = method.getAnnotation(Transactional.class);
        if (transactional == null) {
            transactional = method.getDeclaringClass().getAnnotation(Transactional.class);
        }

        if (transactional == null) {
            return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }

        boolean readOnly = transactional.readOnly();
        DataSourceContext.Type previousType = DataSourceContext.get();

        DataSource ds = dataSourceProvider.getDataSource();
        // Check if we already have a connection (nested transaction)
        if (ConnectionHolder.getConnection(ds) != null) {
             return ReflectiveMethodInvocationAdapter.proceed(invocation);
        }

        Connection conn = null;
        try {
            // 设置数据源路由
            if (readOnly) {
                DataSourceContext.set(DataSourceContext.Type.SLAVE);
                log.debug("Switched to SLAVE dataSource for read-only transaction: {}", method.getName());
            } else {
                DataSourceContext.set(DataSourceContext.Type.MASTER);
                log.debug("Switched to MASTER dataSource for read-write transaction: {}", method.getName());
            }

            conn = ds.getConnection();
            conn.setAutoCommit(false);
            ConnectionHolder.setConnection(ds, conn);
            log.debug("Started transaction for {}", method.getName());

            Object result = ReflectiveMethodInvocationAdapter.proceed(invocation);

            conn.commit();
            log.debug("Committed transaction for {}", method.getName());
            return result;
        } catch (Throwable t) {
            if (conn != null) {
                try {
                    conn.rollback();
                    log.debug("Rolled back transaction for {}", method.getName());
                } catch (Throwable rollbackEx) {
                    log.error("Failed to rollback transaction", rollbackEx);
                }
            }
            log.error("Transaction failed, rolling back", t);
            throw t;
        } finally {
            if (conn != null) {
                ConnectionHolder.removeConnection(ds);
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (Throwable closeEx) {
                    log.error("Failed to close connection", closeEx);
                }
            }
            // 恢复之前的数据源类型
            DataSourceContext.set(previousType);
        }
    }
}
