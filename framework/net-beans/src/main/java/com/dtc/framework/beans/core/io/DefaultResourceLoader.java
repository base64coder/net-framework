package com.dtc.framework.beans.core.io;

import com.dtc.api.annotations.Nullable;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 默认资源加载器实现
 * 可在 ApplicationContext 外部使用的独立实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class DefaultResourceLoader implements ResourceLoader {
    
    @Nullable
    private ClassLoader classLoader;
    
    private final List<ProtocolResolver> protocolResolvers = new ArrayList<>();
    
    public DefaultResourceLoader() {
        this.classLoader = getDefaultClassLoader();
    }
    
    public DefaultResourceLoader(@Nullable ClassLoader classLoader) {
        this.classLoader = classLoader;
    }
    
    @Override
    public Resource getResource(String location) {
        if (location == null) {
            throw new IllegalArgumentException("Location must not be null");
        }
        
        // 尝试协议解析器
        for (ProtocolResolver protocolResolver : this.protocolResolvers) {
            Resource resource = protocolResolver.resolve(location, this);
            if (resource != null) {
                return resource;
            }
        }
        
        // 处理类路径资源
        if (location.startsWith(CLASSPATH_URL_PREFIX)) {
            return new ClassPathResource(location.substring(CLASSPATH_URL_PREFIX.length()), getClassLoader());
        }
        
        // 处理文件系统资源
        try {
            URL url = new URL(location);
            return new UrlResource(url);
        } catch (MalformedURLException ex) {
            // 尝试作为文件系统路径
            return new FileSystemResource(location);
        }
    }
    
    @Override
    @Nullable
    public ClassLoader getClassLoader() {
        return (this.classLoader != null ? this.classLoader : getDefaultClassLoader());
    }
    
    public void setClassLoader(@Nullable ClassLoader classLoader) {
        this.classLoader = classLoader;
    }
    
    /**
     * 添加协议解析器
     */
    public void addProtocolResolver(ProtocolResolver resolver) {
        if (resolver == null) {
            throw new IllegalArgumentException("ProtocolResolver must not be null");
        }
        this.protocolResolvers.add(resolver);
    }
    
    @Nullable
    private static ClassLoader getDefaultClassLoader() {
        ClassLoader cl = null;
        try {
            cl = Thread.currentThread().getContextClassLoader();
        } catch (Throwable ex) {
            // 无法访问线程上下文类加载器
        }
        if (cl == null) {
            cl = DefaultResourceLoader.class.getClassLoader();
            if (cl == null) {
                try {
                    cl = ClassLoader.getSystemClassLoader();
                } catch (Throwable ex) {
                    // 无法访问系统类加载器
                }
            }
        }
        return cl;
    }
    
    /**
     * 协议解析器接口
     * 用于扩展资源加载协议
     */
    public interface ProtocolResolver {
        @Nullable Resource resolve(String location, ResourceLoader resourceLoader);
    }
}

