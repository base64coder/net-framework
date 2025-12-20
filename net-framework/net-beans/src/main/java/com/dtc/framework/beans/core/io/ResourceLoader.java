package com.dtc.framework.beans.core.io;

import com.dtc.api.annotations.Nullable;

/**
 * 资源加载策略接口
 * 用于加载资源（例如类路径或文件系统资源）
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface ResourceLoader {
    
    /** 类路径伪 URL 前缀: "classpath:" */
    String CLASSPATH_URL_PREFIX = "classpath:";
    
    /**
     * 返回指定资源位置的 Resource 句柄
     * 
     * <p>句柄应该始终是可重用的资源描述符，
     * 允许多次调用 {@link Resource#getInputStream()}
     * 
     * <p>必须支持：
     * <ul>
     * <li>完全限定的 URL，例如 "file:C:/test.dat"
     * <li>类路径伪 URL，例如 "classpath:test.dat"
     * <li>相对文件路径，例如 "WEB-INF/test.dat"（实现特定）
     * </ul>
     * 
     * @param location 资源位置
     * @return 对应的 Resource 句柄（不为 null）
     */
    Resource getResource(String location);
    
    /**
     * 暴露此 ResourceLoader 使用的 ClassLoader
     * 
     * @return ClassLoader（如果系统 ClassLoader 不可访问，可能为 null）
     */
    @Nullable ClassLoader getClassLoader();
}

