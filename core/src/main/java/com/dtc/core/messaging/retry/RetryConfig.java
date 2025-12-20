package com.dtc.core.messaging.retry;

/**
 * 消息重试配置
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class RetryConfig {
    
    /**
     * 最大重试次数（默认3次）
     */
    private final int maxRetries;
    
    /**
     * 初始重试延迟（毫秒，默认100ms）
     */
    private final long initialDelayMs;
    
    /**
     * 最大重试延迟（毫秒，默认30秒）
     */
    private final long maxDelayMs;
    
    /**
     * 指数退避乘数（默认2.0）
     */
    private final double backoffMultiplier;
    
    /**
     * 是否启用指数退避（默认true）
     */
    private final boolean exponentialBackoff;
    
    public RetryConfig() {
        this(3, 100, 30000, 2.0, true);
    }
    
    public RetryConfig(int maxRetries, long initialDelayMs, long maxDelayMs, 
                      double backoffMultiplier, boolean exponentialBackoff) {
        this.maxRetries = maxRetries;
        this.initialDelayMs = initialDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.backoffMultiplier = backoffMultiplier;
        this.exponentialBackoff = exponentialBackoff;
    }
    
    public int getMaxRetries() {
        return maxRetries;
    }
    
    public long getInitialDelayMs() {
        return initialDelayMs;
    }
    
    public long getMaxDelayMs() {
        return maxDelayMs;
    }
    
    public double getBackoffMultiplier() {
        return backoffMultiplier;
    }
    
    public boolean isExponentialBackoff() {
        return exponentialBackoff;
    }
    
    /**
     * 计算重试延迟时间（指数退避）
     * 
     * @param retryCount 当前重试次数（从0开始）
     * @return 延迟时间（毫秒）
     */
    public long calculateDelay(int retryCount) {
        if (!exponentialBackoff) {
            return initialDelayMs;
        }
        
        // 指数退避：delay = initialDelay * (multiplier ^ retryCount)
        long delay = (long) (initialDelayMs * Math.pow(backoffMultiplier, retryCount));
        
        // 限制最大延迟
        return Math.min(delay, maxDelayMs);
    }
}
