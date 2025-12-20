package com.dtc.core.persistence.transaction;

import java.sql.Connection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import com.dtc.api.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Connection Holder
 * Holds JDBC connection for current thread
 * 
 * 优化：防止 ThreadLocal 资源泄漏
 * - 确保在 finally 块中清理
 * - 支持连接泄漏检测
 */
public class ConnectionHolder {
    private static final Logger log = LoggerFactory.getLogger(ConnectionHolder.class);
    private static final ThreadLocal<Map<DataSource, Connection>> resources = ThreadLocal.withInitial(ConcurrentHashMap::new);
    
    // 连接泄漏检测：记录连接创建时间
    private static final ThreadLocal<Map<DataSource, Long>> connectionTimestamps = ThreadLocal.withInitial(ConcurrentHashMap::new);
    private static final long LEAK_DETECTION_TIMEOUT = 300000; // 5分钟

    @Nullable
    public static Connection getConnection(DataSource dataSource) {
        Connection conn = resources.get().get(dataSource);
        
        // 连接泄漏检测
        if (conn != null) {
            Long timestamp = connectionTimestamps.get().get(dataSource);
            if (timestamp != null) {
                long duration = System.currentTimeMillis() - timestamp;
                if (duration > LEAK_DETECTION_TIMEOUT) {
                    log.warn("Potential connection leak detected for DataSource: {}, duration: {}ms", 
                            dataSource, duration);
                }
            }
        }
        
        return conn;
    }

    public static void setConnection(DataSource dataSource, Connection connection) {
        resources.get().put(dataSource, connection);
        connectionTimestamps.get().put(dataSource, System.currentTimeMillis());
    }

    public static void removeConnection(DataSource dataSource) {
        resources.get().remove(dataSource);
        connectionTimestamps.get().remove(dataSource);
        
        // 如果 Map 为空，清理 ThreadLocal（防止内存泄漏）
        Map<DataSource, Connection> connMap = resources.get();
        if (connMap.isEmpty()) {
            clear();
        }
    }
    
    /**
     * 清除所有 ThreadLocal 资源
     * 必须在 finally 块中调用，防止线程池复用导致的内存泄漏
     */
    public static void clear() {
        // 检查是否有未关闭的连接
        Map<DataSource, Connection> connMap = resources.get();
        if (!connMap.isEmpty()) {
            log.warn("Clearing ConnectionHolder with {} active connections", connMap.size());
            for (Map.Entry<DataSource, Connection> entry : connMap.entrySet()) {
                try {
                    Connection conn = entry.getValue();
                    if (conn != null && !conn.isClosed()) {
                        log.warn("Closing leaked connection for DataSource: {}", entry.getKey());
                        conn.close();
                    }
                } catch (Exception e) {
                    log.error("Error closing connection during cleanup", e);
                }
            }
        }
        
        resources.remove();
        connectionTimestamps.remove();
    }
    
    /**
     * 获取当前活跃连接数（用于监控）
     */
    public static int getActiveConnectionCount() {
        return resources.get().size();
    }
}

