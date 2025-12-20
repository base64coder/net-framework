package com.dtc.core.web;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;

import java.lang.reflect.Parameter;

/**
 * 处理方法参数解析器接口
 * 负责将HTTP请求参数解析为方法参数值
 * 处理器方法参数解析器接口，用于解析控制器方法的参数
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface HandlerMethodArgumentResolver {

    /**
     * 检查是否支持该参数类型
     * 
     * @param parameter 方法参数
     * @return 是否支持
     */
    boolean supportsParameter(@NotNull Parameter parameter);

    /**
     * 解析参数值
     * 
     * @param parameter 方法参数
     * @param request HTTP请求实体
     * @return 解析后的参数值
     * @throws Exception 解析异常
     */
    @Nullable
    Object resolveArgument(@NotNull Parameter parameter, @NotNull RequestEntity<?> request) throws Exception;
}
