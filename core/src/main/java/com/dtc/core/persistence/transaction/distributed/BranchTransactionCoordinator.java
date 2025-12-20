package com.dtc.core.persistence.transaction.distributed;

/**
 * 分支事务协调器接口
 * 用于与远程服务协调分支事务的提交/回滚
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface BranchTransactionCoordinator {
    
    /**
     * 准备阶段：通知分支事务准备提交
     * 
     * @param branchId 分支事务 ID
     * @param xid 全局事务 ID
     * @param serviceName 服务名称
     * @return true 如果准备成功，false 如果准备失败
     */
    boolean prepare(String branchId, String xid, String serviceName);
    
    /**
     * 提交阶段：通知分支事务提交
     * 
     * @param branchId 分支事务 ID
     * @param xid 全局事务 ID
     * @param serviceName 服务名称
     * @return true 如果提交成功
     */
    boolean commit(String branchId, String xid, String serviceName);
    
    /**
     * 回滚阶段：通知分支事务回滚
     * 
     * @param branchId 分支事务 ID
     * @param xid 全局事务 ID
     * @param serviceName 服务名称
     * @return true 如果回滚成功
     */
    boolean rollback(String branchId, String xid, String serviceName);
}
