package com.dtc.core.persistence.transaction.distributed;

import com.dtc.api.annotations.Nullable;

/**
 * 基于集群的全局事务管理器
 * 
 * 扩展 GlobalTransactionManager，支持分支事务注册
 * 用于与 net-cluster 模块集成
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface ClusterGlobalTransactionManager extends GlobalTransactionManager {
    
    /**
     * 注册分支事务
     * 
     * @param xid 全局事务 ID
     * @param serviceName 服务名称
     * @param dataSourceId 数据源 ID
     */
    void registerBranch(String xid, String serviceName, String dataSourceId);
    
    /**
     * 获取分支事务列表
     * 
     * @param xid 全局事务 ID
     * @return 分支事务列表
     */
    @Nullable
    java.util.List<BranchTransaction> getBranches(String xid);
    
    /**
     * 分支事务信息
     */
    class BranchTransaction {
        private String branchId;
        private String xid;
        private String serviceName;
        private String dataSourceId;
        private BranchStatus status;
        private long registerTime;
        
        public String getBranchId() {
            return branchId;
        }
        
        public void setBranchId(String branchId) {
            this.branchId = branchId;
        }
        
        public String getXid() {
            return xid;
        }
        
        public void setXid(String xid) {
            this.xid = xid;
        }
        
        public String getServiceName() {
            return serviceName;
        }
        
        public void setServiceName(String serviceName) {
            this.serviceName = serviceName;
        }
        
        public String getDataSourceId() {
            return dataSourceId;
        }
        
        public void setDataSourceId(String dataSourceId) {
            this.dataSourceId = dataSourceId;
        }
        
        public BranchStatus getStatus() {
            return status;
        }
        
        public void setStatus(BranchStatus status) {
            this.status = status;
        }
        
        public long getRegisterTime() {
            return registerTime;
        }
        
        public void setRegisterTime(long registerTime) {
            this.registerTime = registerTime;
        }
    }
    
    /**
     * 分支事务状态
     */
    enum BranchStatus {
        REGISTERED,    // 已注册
        PREPARED,      // 已准备
        COMMITTED,     // 已提交
        ROLLED_BACK    // 已回滚
    }
}

