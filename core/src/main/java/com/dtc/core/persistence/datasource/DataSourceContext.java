package com.dtc.core.persistence.datasource;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 数据源上下文
 * 用于在当前线程中存储和获取数据源类型（Master/Slave）
 * 
 * 优化：防止 ThreadLocal 资源泄漏
 * - 确保在 finally 块中清理
 * - 支持上下文泄漏检测
 */
public class DataSourceContext {

    private static final Logger log = LoggerFactory.getLogger(DataSourceContext.class);

    public enum Type {
        MASTER,
        SLAVE
    }

    private static final ThreadLocal<Type> CONTEXT = new ThreadLocal<>();
    
    // 上下文泄漏检测：记录设置时间
    private static final ThreadLocal<Long> contextTimestamp = new ThreadLocal<>();
    private static final long LEAK_DETECTION_TIMEOUT = 300000; // 5分钟

    /**
     * 设置当前数据源类型
     */
    public static void set(@NotNull Type type) {
        CONTEXT.set(type);
        contextTimestamp.set(System.currentTimeMillis());
    }

    /**
     * 获取当前数据源类型
     * 默认为 MASTER
     */
    @NotNull
    public static Type get() {
        Type type = CONTEXT.get();
        
        // 泄漏检测
        Long timestamp = contextTimestamp.get();
        if (timestamp != null) {
            long duration = System.currentTimeMillis() - timestamp;
            if (duration > LEAK_DETECTION_TIMEOUT) {
                log.warn("Potential DataSourceContext leak detected, duration: {}ms", duration);
            }
        }
        
        return type == null ? Type.MASTER : type;
    }

    /**
     * 清除当前数据源类型
     * 必须在 finally 块中调用，防止线程池复用导致的内存泄漏
     */
    public static void clear() {
        CONTEXT.remove();
        contextTimestamp.remove();
    }
    
    /**
     * 检查是否有活跃的上下文（用于监控）
     */
    public static boolean hasActiveContext() {
        return CONTEXT.get() != null;
    }
}

