package com.dtc.core.web.interceptor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * HTTP 处理器拦截器注册表
 * 管理和注册所有 HTTP 请求/响应拦截器（HandlerInterceptor）
 * 
 * 注意：此 HandlerInterceptorRegistry 用于 Web 层的 HTTP 拦截，与 AOP 层的
 * com.dtc.framework.aop.framework.InterceptorRegistry（用于方法拦截）不同
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Singleton
public class HandlerInterceptorRegistry {
    
    private static final Logger log = LoggerFactory.getLogger(HandlerInterceptorRegistry.class);
    
    private final List<HandlerInterceptor> interceptors = new CopyOnWriteArrayList<>();
    
    @Inject
    public HandlerInterceptorRegistry() {
        log.info("Handler Interceptor Registry initialized");
    }
    
    /**
     * 注册拦截器
     * 
     * @param interceptor 拦截器
     */
    public void addInterceptor(@NotNull HandlerInterceptor interceptor) {
        interceptors.add(interceptor);
        // 按优先级排序
        interceptors.sort(Comparator.comparingInt(HandlerInterceptor::getOrder));
        log.info("Registered interceptor: {} with order: {}", interceptor.getName(), interceptor.getOrder());
    }
    
    /**
     * 移除拦截器
     * 
     * @param interceptor 拦截器
     * @return 是否移除成功
     */
    public boolean removeInterceptor(@NotNull HandlerInterceptor interceptor) {
        boolean removed = interceptors.remove(interceptor);
        if (removed) {
            log.info("Removed interceptor: {}", interceptor.getName());
        }
        return removed;
    }
    
    /**
     * 获取所有拦截器
     * 
     * @return 拦截器列表（按优先级排序）
     */
    @NotNull
    public List<HandlerInterceptor> getInterceptors() {
        return new ArrayList<>(interceptors);
    }
    
    /**
     * 执行前置拦截逻辑
     * 
     * @param request HTTP 请求实体
     * @param response HTTP 响应实体
     * @param handler 目标处理器
     * @return {@code true} 如果执行链应该继续，否则 {@code false}
     * @throws Exception 如果在预处理过程中发生错误
     */
    public boolean applyPreHandle(@NotNull RequestEntity<?> request, 
                                  @NotNull ResponseEntity<String> response, 
                                  @NotNull Object handler) throws Exception {
        for (HandlerInterceptor interceptor : interceptors) {
            if (!interceptor.preHandle(request, response, handler)) {
                log.debug("Interceptor {} preHandle returned false, stopping chain.", interceptor.getName());
                return false;
            }
        }
        return true;
    }
    
    /**
     * 执行后置拦截逻辑
     * 
     * @param request HTTP 请求实体
     * @param response HTTP 响应实体
     * @param handler 目标处理器
     * @param modelAndView 处理器返回的模型和视图
     * @throws Exception 如果在后处理过程中发生错误
     */
    public void applyPostHandle(@NotNull RequestEntity<?> request, 
                                @NotNull ResponseEntity<String> response, 
                                @NotNull Object handler,
                                @Nullable Object modelAndView) throws Exception {
        // 逆序执行 postHandle
        for (int i = interceptors.size() - 1; i >= 0; i--) {
            interceptors.get(i).postHandle(request, response, handler, modelAndView);
        }
    }
    
    /**
     * 执行完成后的回调逻辑
     * 
     * @param request HTTP 请求实体
     * @param response HTTP 响应实体
     * @param handler 目标处理器
     * @param ex 处理器执行期间抛出的异常
     * @throws Exception 如果在完成回调过程中发生错误
     */
    public void applyAfterCompletion(@NotNull RequestEntity<?> request, 
                                     @NotNull ResponseEntity<String> response, 
                                     @NotNull Object handler,
                                     @Nullable Exception ex) throws Exception {
        // 逆序执行 afterCompletion
        for (int i = interceptors.size() - 1; i >= 0; i--) {
            interceptors.get(i).afterCompletion(request, response, handler, ex);
        }
    }
    
    /**
     * 清除所有拦截器
     */
    public void clearInterceptors() {
        interceptors.clear();
        log.info("All interceptors cleared");
    }
    
    /**
     * 获取拦截器数量
     * 
     * @return 拦截器数量
     */
    public int getInterceptorCount() {
        return interceptors.size();
    }
}
