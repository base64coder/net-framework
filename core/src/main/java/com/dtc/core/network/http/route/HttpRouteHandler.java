package com.dtc.core.network.http.route;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

/**
 * HTTP 路由处理器接口
 * 用于处理 HTTP 请求并返回响应
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@FunctionalInterface
public interface HttpRouteHandler {

    /**
     * 处理 HTTP 请求
     * 
     * @param request HTTP 请求实体
     * @return HTTP 响应实体
     */
    @NotNull
    ResponseEntity<String> handle(@NotNull RequestEntity<?> request);
}
