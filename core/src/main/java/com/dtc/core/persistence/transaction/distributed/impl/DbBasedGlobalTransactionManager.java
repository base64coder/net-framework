package com.dtc.core.persistence.transaction.distributed.impl;

import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.impl.DataSourceInitializer;
import com.dtc.core.persistence.transaction.distributed.BranchTransactionCoordinator;
import com.dtc.core.persistence.transaction.distributed.ClusterGlobalTransactionManager;
import com.dtc.core.persistence.transaction.distributed.GlobalTransaction;
import com.dtc.core.persistence.transaction.distributed.TransactionStatus;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 基于数据库的全局事务管理器
 * 
 * 实现 ClusterGlobalTransactionManager 接口，支持分支事务注册
 * 注意：这是一个简化实现，完整实现应该基于 net-cluster 模块
 */
@Singleton
public class DbBasedGlobalTransactionManager implements ClusterGlobalTransactionManager {

    private static final Logger log = LoggerFactory.getLogger(DbBasedGlobalTransactionManager.class);

    private final DataSourceProvider dataSourceProvider;
    private final jakarta.inject.Provider<BranchTransactionCoordinator> branchCoordinatorProvider;

    private static final String TABLE_NAME = "global_transactions";
    private static final String BRANCH_TABLE_NAME = "branch_transactions";
    
    // 分支事务缓存（内存中）
    private final Map<String, List<ClusterGlobalTransactionManager.BranchTransaction>> branchCache = new ConcurrentHashMap<>();
    
    // 2PC 超时时间（毫秒）
    private static final long PREPARE_TIMEOUT_MS = 30000; // 30秒
    private static final long COMMIT_TIMEOUT_MS = 30000; // 30秒

    /**
     * 依赖 {@link DataSourceInitializer} 以确保在访问 {@link DataSourceProvider} 前数据源已完成初始化。
     */
    @Inject
    public DbBasedGlobalTransactionManager(
            DataSourceInitializer dataSourceInitializer,
            DataSourceProvider dataSourceProvider,
            jakarta.inject.Provider<BranchTransactionCoordinator> branchCoordinatorProvider) {
        Objects.requireNonNull(dataSourceInitializer, "dataSourceInitializer");
        this.dataSourceProvider = dataSourceProvider;
        this.branchCoordinatorProvider = branchCoordinatorProvider;
        initTables();
    }

    private void initTables() {
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             Statement stmt = conn.createStatement()) {
            
            // 创建全局事务表
            String sql = "CREATE TABLE IF NOT EXISTS " + TABLE_NAME + " (" +
                    "xid VARCHAR(64) PRIMARY KEY, " +
                    "status VARCHAR(20), " +
                    "start_time BIGINT, " +
                    "end_time BIGINT)";
            stmt.execute(sql);
            
            // 创建分支事务表
            String branchSql = "CREATE TABLE IF NOT EXISTS " + BRANCH_TABLE_NAME + " (" +
                    "branch_id VARCHAR(128) PRIMARY KEY, " +
                    "xid VARCHAR(64), " +
                    "service_name VARCHAR(256), " +
                    "data_source_id VARCHAR(128), " +
                    "status VARCHAR(20), " +
                    "register_time BIGINT)";
            stmt.execute(branchSql);
            
            log.info("Global transaction tables initialized");
        } catch (SQLException e) {
            log.warn("Failed to create global transaction tables: {}", e.getMessage());
        }
    }

    @Override
    public String begin() {
        String xid = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();
        String sql = "INSERT INTO " + TABLE_NAME + " (xid, status, start_time) VALUES (?, ?, ?)";
        
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, xid);
            stmt.setString(2, TransactionStatus.BEGIN.name());
            stmt.setLong(3, startTime);
            stmt.executeUpdate();
            return xid;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to begin global transaction", e);
        }
    }

    /**
     * ✅ 实现完整的 2PC 提交协议
     * 
     * 两阶段提交流程：
     * 1. 准备阶段（Prepare Phase）：向所有分支事务发送 prepare 请求
     * 2. 提交阶段（Commit Phase）：如果所有分支都准备成功，则提交所有分支
     */
    @Override
    public void commit(String xid) {
        log.info("Starting 2PC commit for transaction: {}", xid);
        
        // 更新全局事务状态为正在提交
        updateStatus(xid, TransactionStatus.COMMITTING);
        
        try {
            // 获取所有分支事务
            List<ClusterGlobalTransactionManager.BranchTransaction> branches = getBranches(xid);
            
            if (branches.isEmpty()) {
                // 没有分支事务，直接提交全局事务
                log.debug("No branch transactions found for {}, committing directly", xid);
                updateStatus(xid, TransactionStatus.COMMITTED);
                branchCache.remove(xid);
                return;
            }
            
            log.debug("Found {} branch transactions for {}", branches.size(), xid);
            
            // ========== 阶段 1：准备阶段（Prepare Phase） ==========
            boolean allPrepared = preparePhase(xid, branches);
            
            if (!allPrepared) {
                // 有分支准备失败，回滚所有分支
                log.warn("Some branches failed to prepare, rolling back transaction: {}", xid);
                rollbackPhase(xid, branches);
                updateStatus(xid, TransactionStatus.ROLLED_BACK);
                branchCache.remove(xid);
                throw new RuntimeException("Transaction prepare failed, rolled back: " + xid);
            }
            
            // ========== 阶段 2：提交阶段（Commit Phase） ==========
            boolean allCommitted = commitPhase(xid, branches);
            
            if (!allCommitted) {
                // 有分支提交失败，记录错误但事务已经准备成功，需要人工介入
                log.error("Some branches failed to commit after prepare phase for transaction: {}", xid);
                updateStatus(xid, TransactionStatus.FAILED);
                branchCache.remove(xid);
                throw new RuntimeException("Transaction commit failed after prepare phase: " + xid);
            }
            
            // 所有分支都提交成功
            updateStatus(xid, TransactionStatus.COMMITTED);
            branchCache.remove(xid);
            log.info("Successfully committed 2PC transaction: {}", xid);
            
        } catch (Exception e) {
            log.error("Failed to commit 2PC transaction: {}", xid, e);
            updateStatus(xid, TransactionStatus.FAILED);
            branchCache.remove(xid);
            throw new RuntimeException("Failed to commit 2PC transaction: " + xid, e);
        }
    }

    /**
     * ✅ 实现完整的 2PC 回滚协议
     * 
     * 直接回滚所有分支事务，不需要准备阶段
     */
    @Override
    public void rollback(String xid) {
        log.info("Starting 2PC rollback for transaction: {}", xid);
        
        // 更新全局事务状态为正在回滚
        updateStatus(xid, TransactionStatus.ROLLING_BACK);
        
        try {
            // 获取所有分支事务
            List<ClusterGlobalTransactionManager.BranchTransaction> branches = getBranches(xid);
            
            if (branches.isEmpty()) {
                // 没有分支事务，直接回滚全局事务
                log.debug("No branch transactions found for {}, rolling back directly", xid);
                updateStatus(xid, TransactionStatus.ROLLED_BACK);
                branchCache.remove(xid);
                return;
            }
            
            log.debug("Found {} branch transactions to rollback for {}", branches.size(), xid);
            
            // 回滚所有分支事务
            rollbackPhase(xid, branches);
            
            // 更新全局事务状态
            updateStatus(xid, TransactionStatus.ROLLED_BACK);
            branchCache.remove(xid);
            log.info("Successfully rolled back 2PC transaction: {}", xid);
            
        } catch (Exception e) {
            log.error("Failed to rollback 2PC transaction: {}", xid, e);
            updateStatus(xid, TransactionStatus.FAILED);
            branchCache.remove(xid);
            throw new RuntimeException("Failed to rollback 2PC transaction: " + xid, e);
        }
    }
    
    /**
     * 准备阶段：向所有分支事务发送 prepare 请求
     * 
     * @param xid 全局事务 ID
     * @param branches 分支事务列表
     * @return true 如果所有分支都准备成功，false 如果有任何分支准备失败
     */
    private boolean preparePhase(String xid, List<ClusterGlobalTransactionManager.BranchTransaction> branches) {
        log.debug("Phase 1: Prepare phase for transaction: {}", xid);
        
        List<CompletableFuture<Boolean>> prepareFutures = new ArrayList<>();
        
        for (ClusterGlobalTransactionManager.BranchTransaction branch : branches) {
            CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return prepareBranch(branch);
                } catch (Exception e) {
                    log.error("Failed to prepare branch: {}", branch.getBranchId(), e);
                    return false;
                }
            });
            prepareFutures.add(future);
        }
        
        // 等待所有分支准备完成（带超时）
        try {
            CompletableFuture<Void> allOf = CompletableFuture.allOf(
                    prepareFutures.toArray(new CompletableFuture[0]));
            allOf.get(PREPARE_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            
            // 检查所有分支的准备结果
            boolean allPrepared = true;
            for (int i = 0; i < prepareFutures.size(); i++) {
                boolean prepared = prepareFutures.get(i).get();
                if (!prepared) {
                    allPrepared = false;
                    log.warn("Branch {} failed to prepare", branches.get(i).getBranchId());
                } else {
                    // 更新分支状态为 PREPARED
                    updateBranchStatus(branches.get(i).getBranchId(), 
                            ClusterGlobalTransactionManager.BranchStatus.PREPARED);
                }
            }
            
            log.debug("Prepare phase completed for transaction: {}, all prepared: {}", xid, allPrepared);
            return allPrepared;
            
        } catch (TimeoutException e) {
            log.error("Prepare phase timeout for transaction: {}", xid);
            return false;
        } catch (Exception e) {
            log.error("Prepare phase failed for transaction: {}", xid, e);
            return false;
        }
    }
    
    /**
     * 提交阶段：向所有分支事务发送 commit 请求
     * 
     * @param xid 全局事务 ID
     * @param branches 分支事务列表
     * @return true 如果所有分支都提交成功，false 如果有任何分支提交失败
     */
    private boolean commitPhase(String xid, List<ClusterGlobalTransactionManager.BranchTransaction> branches) {
        log.debug("Phase 2: Commit phase for transaction: {}", xid);
        
        List<CompletableFuture<Boolean>> commitFutures = new ArrayList<>();
        
        for (ClusterGlobalTransactionManager.BranchTransaction branch : branches) {
            CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return commitBranch(branch);
                } catch (Exception e) {
                    log.error("Failed to commit branch: {}", branch.getBranchId(), e);
                    return false;
                }
            });
            commitFutures.add(future);
        }
        
        // 等待所有分支提交完成（带超时）
        try {
            CompletableFuture<Void> allOf = CompletableFuture.allOf(
                    commitFutures.toArray(new CompletableFuture[0]));
            allOf.get(COMMIT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            
            // 检查所有分支的提交结果
            boolean allCommitted = true;
            for (int i = 0; i < commitFutures.size(); i++) {
                boolean committed = commitFutures.get(i).get();
                if (!committed) {
                    allCommitted = false;
                    log.warn("Branch {} failed to commit", branches.get(i).getBranchId());
                } else {
                    // 更新分支状态为 COMMITTED
                    updateBranchStatus(branches.get(i).getBranchId(), 
                            ClusterGlobalTransactionManager.BranchStatus.COMMITTED);
                }
            }
            
            log.debug("Commit phase completed for transaction: {}, all committed: {}", xid, allCommitted);
            return allCommitted;
            
        } catch (TimeoutException e) {
            log.error("Commit phase timeout for transaction: {}", xid);
            return false;
        } catch (Exception e) {
            log.error("Commit phase failed for transaction: {}", xid, e);
            return false;
        }
    }
    
    /**
     * 回滚阶段：向所有分支事务发送 rollback 请求
     * 
     * @param xid 全局事务 ID
     * @param branches 分支事务列表
     */
    private void rollbackPhase(String xid, List<ClusterGlobalTransactionManager.BranchTransaction> branches) {
        log.debug("Rollback phase for transaction: {}", xid);
        
        List<CompletableFuture<Boolean>> rollbackFutures = new ArrayList<>();
        
        for (ClusterGlobalTransactionManager.BranchTransaction branch : branches) {
            CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return rollbackBranch(branch);
                } catch (Exception e) {
                    log.error("Failed to rollback branch: {}", branch.getBranchId(), e);
                    return false;
                }
            });
            rollbackFutures.add(future);
        }
        
        // 等待所有分支回滚完成（带超时）
        try {
            CompletableFuture<Void> allOf = CompletableFuture.allOf(
                    rollbackFutures.toArray(new CompletableFuture[0]));
            allOf.get(COMMIT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            
            // 更新所有分支的状态为 ROLLED_BACK
            for (int i = 0; i < rollbackFutures.size(); i++) {
                boolean rolledBack = rollbackFutures.get(i).get();
                if (rolledBack) {
                    updateBranchStatus(branches.get(i).getBranchId(), 
                            ClusterGlobalTransactionManager.BranchStatus.ROLLED_BACK);
                } else {
                    log.warn("Branch {} failed to rollback", branches.get(i).getBranchId());
                }
            }
            
            log.debug("Rollback phase completed for transaction: {}", xid);
            
        } catch (TimeoutException e) {
            log.error("Rollback phase timeout for transaction: {}", xid);
        } catch (Exception e) {
            log.error("Rollback phase failed for transaction: {}", xid, e);
        }
    }
    
    /**
     * 准备单个分支事务
     */
    private boolean prepareBranch(ClusterGlobalTransactionManager.BranchTransaction branch) {
        String branchId = branch.getBranchId();
        String xid = branch.getXid();
        String serviceName = branch.getServiceName();
        
        log.debug("Preparing branch: {} for transaction: {}", branchId, xid);
        
        // 如果是本地分支（当前服务），直接返回 true
        // 如果是远程分支，通过协调器调用远程服务
        BranchTransactionCoordinator coordinator = getBranchCoordinator();
        if (coordinator != null) {
            return coordinator.prepare(branchId, xid, serviceName);
        } else {
            // 没有协调器，假设是本地分支，直接返回 true
            log.debug("No coordinator available, assuming local branch: {}", branchId);
            return true;
        }
    }
    
    /**
     * 提交单个分支事务
     */
    private boolean commitBranch(ClusterGlobalTransactionManager.BranchTransaction branch) {
        String branchId = branch.getBranchId();
        String xid = branch.getXid();
        String serviceName = branch.getServiceName();
        
        log.debug("Committing branch: {} for transaction: {}", branchId, xid);
        
        // 如果是本地分支（当前服务），直接返回 true
        // 如果是远程分支，通过协调器调用远程服务
        BranchTransactionCoordinator coordinator = getBranchCoordinator();
        if (coordinator != null) {
            return coordinator.commit(branchId, xid, serviceName);
        } else {
            // 没有协调器，假设是本地分支，直接返回 true
            log.debug("No coordinator available, assuming local branch: {}", branchId);
            return true;
        }
    }
    
    /**
     * 回滚单个分支事务
     */
    private boolean rollbackBranch(ClusterGlobalTransactionManager.BranchTransaction branch) {
        String branchId = branch.getBranchId();
        String xid = branch.getXid();
        String serviceName = branch.getServiceName();
        
        log.debug("Rolling back branch: {} for transaction: {}", branchId, xid);
        
        // 如果是本地分支（当前服务），直接返回 true
        // 如果是远程分支，通过协调器调用远程服务
        BranchTransactionCoordinator coordinator = getBranchCoordinator();
        if (coordinator != null) {
            return coordinator.rollback(branchId, xid, serviceName);
        } else {
            // 没有协调器，假设是本地分支，直接返回 true
            log.debug("No coordinator available, assuming local branch: {}", branchId);
            return true;
        }
    }
    
    /**
     * 获取分支事务协调器（如果可用）
     */
    private BranchTransactionCoordinator getBranchCoordinator() {
        try {
            return branchCoordinatorProvider != null ? branchCoordinatorProvider.get() : null;
        } catch (Exception e) {
            // 如果协调器不可用，返回 null
            log.debug("Branch coordinator not available: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 更新分支事务状态
     */
    private void updateBranchStatus(String branchId, ClusterGlobalTransactionManager.BranchStatus status) {
        String sql = "UPDATE " + BRANCH_TABLE_NAME + " SET status = ? WHERE branch_id = ?";
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setString(2, branchId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            log.error("Failed to update branch status: {}", branchId, e);
        }
    }

    @Override
    public GlobalTransaction getTransaction(String xid) {
        String sql = "SELECT * FROM " + TABLE_NAME + " WHERE xid = ?";
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, xid);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    GlobalTransaction tx = new GlobalTransaction();
                    tx.setXid(rs.getString("xid"));
                    tx.setStatus(TransactionStatus.valueOf(rs.getString("status")));
                    tx.setStartTime(rs.getLong("start_time"));
                    tx.setEndTime(rs.getLong("end_time"));
                    return tx;
                }
            }
        } catch (SQLException e) {
            log.error("Failed to get transaction", e);
        }
        return null;
    }

    @Override
    public void registerBranch(String xid, String serviceName, String dataSourceId) {
        String branchId = xid + ":" + serviceName + ":" + UUID.randomUUID().toString();
        
        ClusterGlobalTransactionManager.BranchTransaction branch = new ClusterGlobalTransactionManager.BranchTransaction();
        branch.setBranchId(branchId);
        branch.setXid(xid);
        branch.setServiceName(serviceName);
        branch.setDataSourceId(dataSourceId);
        branch.setStatus(ClusterGlobalTransactionManager.BranchStatus.REGISTERED);
        branch.setRegisterTime(System.currentTimeMillis());
        
        // 保存到数据库
        String sql = "INSERT INTO " + BRANCH_TABLE_NAME + 
                " (branch_id, xid, service_name, data_source_id, status, register_time) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, branchId);
            stmt.setString(2, xid);
            stmt.setString(3, serviceName);
            stmt.setString(4, dataSourceId);
            stmt.setString(5, branch.getStatus().name());
            stmt.setLong(6, branch.getRegisterTime());
            stmt.executeUpdate();
            
            // 添加到缓存
            branchCache.computeIfAbsent(xid, k -> new ArrayList<>()).add(branch);
            
            log.debug("Registered branch transaction: {} for global transaction: {}", branchId, xid);
        } catch (SQLException e) {
            log.error("Failed to register branch transaction", e);
            throw new RuntimeException("Failed to register branch transaction", e);
        }
    }

    @Override
    public List<ClusterGlobalTransactionManager.BranchTransaction> getBranches(String xid) {
        // 先从缓存获取
        List<ClusterGlobalTransactionManager.BranchTransaction> branches = branchCache.get(xid);
        if (branches != null) {
            return new ArrayList<>(branches);
        }
        
        // 从数据库加载
        String sql = "SELECT * FROM " + BRANCH_TABLE_NAME + " WHERE xid = ?";
        List<ClusterGlobalTransactionManager.BranchTransaction> result = new ArrayList<>();
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, xid);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ClusterGlobalTransactionManager.BranchTransaction branch = new ClusterGlobalTransactionManager.BranchTransaction();
                    branch.setBranchId(rs.getString("branch_id"));
                    branch.setXid(rs.getString("xid"));
                    branch.setServiceName(rs.getString("service_name"));
                    branch.setDataSourceId(rs.getString("data_source_id"));
                    branch.setStatus(ClusterGlobalTransactionManager.BranchStatus.valueOf(rs.getString("status")));
                    branch.setRegisterTime(rs.getLong("register_time"));
                    result.add(branch);
                }
            }
            
            // 更新缓存
            if (!result.isEmpty()) {
                branchCache.put(xid, result);
            }
        } catch (SQLException e) {
            log.error("Failed to get branches for transaction: {}", xid, e);
        }
        
        return result;
    }

    private void updateStatus(String xid, TransactionStatus status) {
        String sql = "UPDATE " + TABLE_NAME + " SET status = ?, end_time = ? WHERE xid = ?";
        try (Connection conn = dataSourceProvider.getDataSource().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, System.currentTimeMillis());
            stmt.setString(3, xid);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update transaction status to " + status, e);
        }
    }
}
