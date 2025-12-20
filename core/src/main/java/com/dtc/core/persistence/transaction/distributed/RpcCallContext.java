package com.dtc.core.persistence.transaction.distributed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RPC调用标记上下文
 * 用于标记当前事务中是否有RPC调用
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class RpcCallContext {
    private static final Logger log = LoggerFactory.getLogger(RpcCallContext.class);
    private static final ThreadLocal<Boolean> HAS_RPC_CALL = new ThreadLocal<>();
    private static final ThreadLocal<Integer> RPC_CALL_COUNT = new ThreadLocal<>();

    /**
     * 标记有RPC调用
     */
    public static void markRpcCall() {
        HAS_RPC_CALL.set(true);
        Integer currentCount = RPC_CALL_COUNT.get();
        int newCount = (currentCount == null ? 0 : currentCount) + 1;
        RPC_CALL_COUNT.set(newCount);
        log.debug("Marked RPC call, total count: {}", newCount);
    }

    /**
     * 检查是否有RPC调用
     */
    public static boolean hasRpcCall() {
        Boolean hasCall = HAS_RPC_CALL.get();
        return hasCall != null && hasCall;
    }

    /**
     * 获取RPC调用次数
     */
    public static int getRpcCallCount() {
        Integer count = RPC_CALL_COUNT.get();
        return count == null ? 0 : count;
    }

    /**
     * 清除RPC调用标记（在事务结束时调用）
     */
    public static void clear() {
        HAS_RPC_CALL.remove();
        RPC_CALL_COUNT.remove();
    }

    /**
     * 重置计数器（用于嵌套事务）
     */
    public static void reset() {
        HAS_RPC_CALL.set(false);
        RPC_CALL_COUNT.set(0);
    }
}
