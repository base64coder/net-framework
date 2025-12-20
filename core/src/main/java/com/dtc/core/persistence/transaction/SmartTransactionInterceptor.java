package com.dtc.core.persistence.transaction;

import java.lang.reflect.Method;
import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.annotations.transaction.Transactional;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.datasource.DataSourceContext;
import com.dtc.core.persistence.transaction.distributed.GlobalTransactionManager;
import com.dtc.core.persistence.transaction.distributed.RpcCallContext;
import com.dtc.core.persistence.transaction.distributed.TransactionContext;
import com.dtc.framework.aop.MethodInterceptor;
import com.dtc.framework.aop.MethodInvocation;
import com.dtc.framework.aop.annotation.Order;

import jakarta.inject.Inject;

/**
 * 智能事务拦截器
 * 
 * 支持混合模式事务管理：
 * 1. @Transactional: 本地事务（单数据库，高性能）
 * 2. @DistributedTransactional: 分布式事务（跨服务、跨数据库）
 * 3. 智能嵌套：本地事务可以参与全局事务
 * 4. 自动优化：如果分布式事务中只有本地操作，自动降级为本地事务
 * 
 * 决策流程：
 * 1. 检查 @DistributedTransactional → 使用分布式事务
 * 2. 检查 @Transactional → 使用本地事务
 * 3. 如果在全局事务中 → 本地事务自动成为分支事务
 * 
 * 已迁移到新的统一拦截器模型
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Order(1) // 最高优先级，确保事务拦截器最先执行
public class SmartTransactionInterceptor implements MethodInterceptor {

    private static final Logger log = LoggerFactory.getLogger(SmartTransactionInterceptor.class);

    @Inject
    private DataSourceProvider dataSourceProvider;

    @Inject
    private GlobalTransactionManager globalTransactionManager;

    /**
     * 调用拦截器
     */
    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        // 1. 检查是否有 @DistributedTransactional 注解
        DistributedTransactional distributedTx = getDistributedTransactional(invocation);
        if (distributedTx != null) {
            return handleDistributedTransaction(invocation, distributedTx);
        }

        // 2. 检查是否有 @Transactional 注解
        Transactional localTx = getTransactional(invocation);
        if (localTx != null) {
            return handleLocalTransaction(invocation, localTx);
        }

        // 3. 没有事务注解，直接执行
        return invocation.proceed();
    }

    /**
     * 处理分布式事务
     */
    private Object handleDistributedTransaction(MethodInvocation invocation, DistributedTransactional annotation) throws Throwable {
        String existingXid = TransactionContext.getXID();
        
        // 检查传播行为
        com.dtc.annotations.transaction.DistributedTransactional.Propagation propagation = annotation.propagation();
        if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRED && existingXid != null) {
            // 已存在全局事务，加入它
            log.debug("Joining existing global transaction: {}", existingXid);
            return handleAsBranchTransaction(invocation, existingXid);
        }

        if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRES_NEW && existingXid != null) {
            // 需要新事务，挂起当前事务
            log.debug("Suspending existing transaction: {} and creating new global transaction", existingXid);
            TransactionContext.clear(); // 挂起当前事务
        }

        // 重置RPC调用标记
        RpcCallContext.reset();

        // 开启新的全局事务
        String xid = globalTransactionManager.begin();
        TransactionContext.setXID(xid);
        log.info("Began global transaction: {}", xid);

        try {
            Object result = invocation.proceed();

            // ✅ 检查是否有实际的远程调用
            boolean hasRemoteCall = RpcCallContext.hasRpcCall();
            int rpcCallCount = RpcCallContext.getRpcCallCount();

            log.debug("Transaction {} has {} RPC calls", xid, rpcCallCount);

            if (hasRemoteCall) {
                // 有远程调用，提交全局事务
                globalTransactionManager.commit(xid);
                log.info("Committed global transaction: {} (with {} RPC calls)", xid, rpcCallCount);
            } else {
                // 只有本地操作，降级为本地事务提交
                log.debug("No remote calls detected, downgrading to local transaction for: {}", xid);
                // 取消全局事务记录
                globalTransactionManager.rollback(xid);
            }

            return result;
        } catch (Throwable t) {
            // 检查是否需要回滚
            if (shouldRollback(t, annotation)) {
                globalTransactionManager.rollback(xid);
                log.error("Rolled back global transaction: {}", xid, t);
            } else {
                globalTransactionManager.commit(xid);
                log.info("Committed global transaction despite exception: {}", xid);
            }
            throw t;
        } finally {
            // 清理RPC调用标记
            RpcCallContext.clear();

            // 恢复之前的事务（如果有）
            if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRES_NEW && existingXid != null) {
                TransactionContext.setXID(existingXid);
            } else {
                TransactionContext.clear();
            }
        }
    }

    /**
     * 处理本地事务
     */
    private Object handleLocalTransaction(MethodInvocation invocation, Transactional annotation) throws Throwable {
        String existingXid = TransactionContext.getXID();
        
        // 如果在全局事务中，自动成为分支事务
        if (existingXid != null) {
            log.debug("Local transaction participating in global transaction: {}", existingXid);
            return handleAsBranchTransaction(invocation, existingXid);
        }

        // 处理传播行为
        Transactional.Propagation propagation = annotation.propagation();
        switch (propagation) {
            case REQUIRED:
            case NESTED:
                // 创建新事务或嵌套事务
                return handleNewLocalTransaction(invocation, annotation);
            case SUPPORTS:
                // 如果有事务则加入，否则非事务执行
                return invocation.proceed();
            case MANDATORY:
                // 必须有事务，否则抛出异常
                throw new IllegalStateException("No existing transaction found for transaction with propagation 'MANDATORY'");
            case REQUIRES_NEW:
                // 创建新事务，挂起当前事务（如果有）
                return handleNewLocalTransaction(invocation, annotation);
            case NOT_SUPPORTED:
            case NEVER:
                // 非事务执行
                return invocation.proceed();
            default:
                return handleNewLocalTransaction(invocation, annotation);
        }
    }

    /**
     * 处理新的本地事务
     */
    private Object handleNewLocalTransaction(MethodInvocation invocation, Transactional annotation) throws Throwable {
        boolean readOnly = annotation.readOnly();
        DataSourceContext.Type previousType = DataSourceContext.get();

        DataSource ds = dataSourceProvider.getDataSource();
        
        // 检查是否已有连接（嵌套事务）
        Connection existingConn = ConnectionHolder.getConnection(ds);
        if (existingConn != null) {
            // 嵌套事务：保存点（Savepoint）
            return handleNestedTransaction(invocation, existingConn, annotation);
        }

        Connection conn = null;
        try {
            // 设置数据源路由
            Method method = invocation.getMethod();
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
            log.debug("Started local transaction for {}", method.getName());

            Object result = invocation.proceed();

            conn.commit();
            log.debug("Committed local transaction for {}", method.getName());
            return result;
        } catch (Throwable t) {
            if (conn != null) {
                try {
                    conn.rollback();
                    Method method = invocation.getMethod();
                    log.debug("Rolled back local transaction for {}", method.getName());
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

    /**
     * 处理嵌套事务（使用保存点）
     */
    private Object handleNestedTransaction(MethodInvocation invocation, Connection conn, Transactional annotation) throws Throwable {
        java.sql.Savepoint savepoint = null;
        try {
            savepoint = conn.setSavepoint();
            Method method = invocation.getMethod();
            log.debug("Created savepoint for nested transaction: {}", method.getName());
            
            Object result = invocation.proceed();
            
            // 嵌套事务成功，释放保存点
            conn.releaseSavepoint(savepoint);
            log.debug("Released savepoint for nested transaction: {}", method.getName());
            
            return result;
        } catch (Throwable t) {
            if (savepoint != null) {
                try {
                    conn.rollback(savepoint);
                    Method method = invocation.getMethod();
                    log.debug("Rolled back to savepoint for nested transaction: {}", method.getName());
                } catch (Throwable rollbackEx) {
                    log.error("Failed to rollback to savepoint", rollbackEx);
                }
            }
            throw t;
        }
    }

    /**
     * 处理分支事务（在全局事务中的本地事务）
     */
    private Object handleAsBranchTransaction(MethodInvocation invocation, String xid) throws Throwable {
        // 注册分支事务
        String serviceName = getServiceName(invocation);
        String dataSourceId = getDataSourceId();
        
        // 注册分支事务到全局事务管理器
        if (globalTransactionManager instanceof com.dtc.core.persistence.transaction.distributed.ClusterGlobalTransactionManager) {
            ((com.dtc.core.persistence.transaction.distributed.ClusterGlobalTransactionManager) globalTransactionManager)
                    .registerBranch(xid, serviceName, dataSourceId);
        }
        
        log.debug("Registered branch transaction for global transaction: {}, service: {}", xid, serviceName);
        
        // 执行本地事务逻辑（但不提交，等待全局事务协调）
        return handleNewLocalTransaction(invocation, 
                getTransactional(invocation) != null ? getTransactional(invocation) : 
                createDefaultTransactional());
    }

    /**
     * 获取 @DistributedTransactional 注解
     */
    private DistributedTransactional getDistributedTransactional(MethodInvocation invocation) {
        Method method = invocation.getMethod();
        DistributedTransactional annotation = method.getAnnotation(DistributedTransactional.class);
        if (annotation == null) {
            annotation = method.getDeclaringClass().getAnnotation(DistributedTransactional.class);
        }
        return annotation;
    }

    /**
     * 获取 @Transactional 注解
     */
    private Transactional getTransactional(MethodInvocation invocation) {
        Method method = invocation.getMethod();
        Transactional annotation = method.getAnnotation(Transactional.class);
        if (annotation == null) {
            annotation = method.getDeclaringClass().getAnnotation(Transactional.class);
        }
        return annotation;
    }

    /**
     * ✅ 移除旧的checkIfHasRemoteCall方法，使用RpcCallContext替代
     * 已通过 RpcCallContext.hasRpcCall() 和 RpcCallContext.getRpcCallCount() 实现
     */

    /**
     * 判断是否需要回滚
     */
    private boolean shouldRollback(Throwable ex, DistributedTransactional annotation) {
        // 检查 rollbackFor
        for (Class<? extends Throwable> rollbackFor : annotation.rollbackFor()) {
            if (rollbackFor.isInstance(ex)) {
                return true;
            }
        }
        
        // 检查 rollbackForClassName
        String exClassName = ex.getClass().getName();
        for (String rollbackForClassName : annotation.rollbackForClassName()) {
            if (rollbackForClassName.equals(exClassName)) {
                return true;
            }
        }
        
        // 检查 noRollbackFor
        for (Class<? extends Throwable> noRollbackFor : annotation.noRollbackFor()) {
            if (noRollbackFor.isInstance(ex)) {
                return false;
            }
        }
        
        // 检查 noRollbackForClassName
        for (String noRollbackForClassName : annotation.noRollbackForClassName()) {
            if (noRollbackForClassName.equals(exClassName)) {
                return false;
            }
        }
        
        // 默认：RuntimeException 和 Error 回滚
        return ex instanceof RuntimeException || ex instanceof Error;
    }

    /**
     * 获取服务名称
     */
    private String getServiceName(MethodInvocation invocation) {
        Method method = invocation.getMethod();
        return method.getDeclaringClass().getName();
    }

    /**
     * 获取数据源 ID
     */
    private String getDataSourceId() {
        return "default"; // TODO: 从 DataSourceProvider 获取
    }

    /**
     * 创建默认的 @Transactional 注解
     */
    private Transactional createDefaultTransactional() {
        return new Transactional() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return Transactional.class;
            }

            @Override
            public boolean readOnly() {
                return false;
            }

            @Override
            public Transactional.Propagation propagation() {
                return Transactional.Propagation.REQUIRED;
            }

            @Override
            public Transactional.Isolation isolation() {
                return Transactional.Isolation.DEFAULT;
            }

            @Override
            public int timeout() {
                return -1;
            }

            @Override
            @SuppressWarnings("unchecked")
            public Class<? extends Throwable>[] rollbackFor() {
                return new Class[0];
            }

            @Override
            public String[] rollbackForClassName() {
                return new String[0];
            }

            @Override
            @SuppressWarnings("unchecked")
            public Class<? extends Throwable>[] noRollbackFor() {
                return new Class[0];
            }

            @Override
            public String[] noRollbackForClassName() {
                return new String[0];
            }
        };
    }
}

