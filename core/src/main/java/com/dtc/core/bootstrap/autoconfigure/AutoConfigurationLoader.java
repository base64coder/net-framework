package com.dtc.core.bootstrap.autoconfigure;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 自动配置加载器
 * 
 * 从 META-INF 文件中加载自动配置类列表。
 * 支持以下路径：
 * - META-INF/dtc/autoconfigure.imports
 * - META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports (兼容 Spring Boot)
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AutoConfigurationLoader {
    
    private static final Logger log = LoggerFactory.getLogger(AutoConfigurationLoader.class);
    
    /**
     * 默认的自动配置文件路径
     */
    private static final String[] DEFAULT_AUTOCONFIGURE_IMPORTS = {
        "META-INF/dtc/autoconfigure.imports",
        "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"
    };
    
    /**
     * 加载所有自动配置类
     * 
     * @param classLoader 类加载器
     * @return 自动配置类名称列表
     */
    @NotNull
    public static List<String> loadAutoConfigurationClasses(@NotNull ClassLoader classLoader) {
        Set<String> configurations = new LinkedHashSet<>();
        
        for (String location : DEFAULT_AUTOCONFIGURE_IMPORTS) {
            try {
                Enumeration<URL> urls = classLoader.getResources(location);
                while (urls.hasMoreElements()) {
                    URL url = urls.nextElement();
                    loadAutoConfigurationClasses(url, configurations);
                }
            } catch (IOException e) {
                log.debug("Failed to load auto-configuration from location: {}", location, e);
            }
        }
        
        List<String> result = new ArrayList<>(configurations);
        log.debug("Loaded {} auto-configuration classes", result.size());
        return result;
    }
    
    /**
     * 从指定 URL 加载自动配置类
     * 
     * @param url 资源 URL
     * @param configurations 配置类集合
     */
    private static void loadAutoConfigurationClasses(@NotNull URL url, @NotNull Set<String> configurations) {
        try (InputStream inputStream = url.openStream();
             BufferedReader reader = new BufferedReader(
                 new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                // 跳过空行和注释
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                
                // 移除行尾注释
                int commentIndex = line.indexOf('#');
                if (commentIndex >= 0) {
                    line = line.substring(0, commentIndex).trim();
                }
                
                if (!line.isEmpty()) {
                    configurations.add(line);
                    log.trace("Found auto-configuration class: {}", line);
                }
            }
        } catch (IOException e) {
            log.warn("Failed to read auto-configuration from URL: {}", url, e);
        }
    }
    
    /**
     * 过滤自动配置类（排除指定的类）
     * 
     * @param configurations 原始配置类列表
     * @param excludes 要排除的类
     * @param excludeNames 要排除的类名
     * @return 过滤后的配置类列表
     */
    @NotNull
    public static List<String> filterExclusions(
            @NotNull List<String> configurations,
            @Nullable Class<?>[] excludes,
            @Nullable String[] excludeNames) {
        
        if ((excludes == null || excludes.length == 0) && 
            (excludeNames == null || excludeNames.length == 0)) {
            return configurations;
        }
        
        Set<String> excludeSet = new LinkedHashSet<>();
        
        // 添加类对象对应的类名
        if (excludes != null) {
            for (Class<?> exclude : excludes) {
                excludeSet.add(exclude.getName());
            }
        }
        
        // 添加类名
        if (excludeNames != null) {
            for (String excludeName : excludeNames) {
                excludeSet.add(excludeName);
            }
        }
        
        List<String> filtered = new ArrayList<>();
        for (String configuration : configurations) {
            if (!excludeSet.contains(configuration)) {
                filtered.add(configuration);
            } else {
                log.debug("Excluding auto-configuration class: {}", configuration);
            }
        }
        
        return filtered;
    }
}
