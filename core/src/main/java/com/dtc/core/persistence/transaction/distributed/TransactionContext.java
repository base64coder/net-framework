package com.dtc.core.persistence.transaction.distributed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 分布式事务上下文
 * 用于在线程间传递 XID
 * 
 * 优化：防止 ThreadLocal 资源泄漏
 * - 确保在 finally 块中清理
 * - 支持上下文泄漏检测
 */
public class TransactionContext {
    private static final Logger log = LoggerFactory.getLogger(TransactionContext.class);
    private static final ThreadLocal<String> CURRENT_XID = new ThreadLocal<>();
    
    // 上下文泄漏检测：记录设置时间
    private static final ThreadLocal<Long> xidTimestamp = new ThreadLocal<>();
    private static final long LEAK_DETECTION_TIMEOUT = 300000; // 5分钟

    /**
     * 获取当前事务 XID
     */
    public static String getXID() {
        String xid = CURRENT_XID.get();
        
        // 泄漏检测
        if (xid != null) {
            Long timestamp = xidTimestamp.get();
            if (timestamp != null) {
                long duration = System.currentTimeMillis() - timestamp;
                if (duration > LEAK_DETECTION_TIMEOUT) {
                    log.warn("Potential TransactionContext leak detected for XID: {}, duration: {}ms", 
                            xid, duration);
                }
            }
        }
        
        return xid;
    }

    /**
     * 设置当前事务 XID
     */
    public static void setXID(String xid) {
        CURRENT_XID.set(xid);
        xidTimestamp.set(System.currentTimeMillis());
    }

    /**
     * 清除当前事务 XID
     * 必须在 finally 块中调用，防止线程池复用导致的内存泄漏
     */
    public static void clear() {
        CURRENT_XID.remove();
        xidTimestamp.remove();
    }
    
    /**
     * 检查是否有活跃的事务上下文（用于监控）
     */
    public static boolean hasActiveContext() {
        return CURRENT_XID.get() != null;
    }
}

