package com.dtc.core.web.filter;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * 过滤器链接口
 * 用于管理过滤器的执行顺序
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface FilterChain {
    
    /**
     * 执行下一个过滤器或目标处理器
     * 
     * @param request HTTP 请求实体
     * @param response HTTP 响应实体
     */
    void doFilter(@NotNull RequestEntity<?> request, @NotNull ResponseEntity<String> response);
}

