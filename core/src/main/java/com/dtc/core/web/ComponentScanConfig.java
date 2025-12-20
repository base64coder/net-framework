package com.dtc.core.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.api.annotations.NotNull;
import com.dtc.framework.context.ApplicationContext;

/**
 * 组件扫描配置
 * 从 ApplicationContext 中查找 @ComponentScan 注解，提取扫描配置
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ComponentScanConfig {
    
    private static final Logger log = LoggerFactory.getLogger(ComponentScanConfig.class);
    
    private final @NotNull ApplicationContext applicationContext;
    private final @NotNull List<String> basePackages;
    
    public ComponentScanConfig(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
        this.basePackages = new ArrayList<>();
        extractComponentScanConfig();
    }
    
    /**
     * 从 ApplicationContext 中提取 @ComponentScan 配置
     */
    private void extractComponentScanConfig() {
        try {
            // 方法1：从已注册的 Bean 中查找
            Map<String, Object> beans = applicationContext.getBeansOfType(Object.class);
            
            for (Map.Entry<String, Object> entry : beans.entrySet()) {
                Object bean = entry.getValue();
                if (bean == null) {
                    continue;
                }
                
                Class<?> beanType = bean.getClass();
                
                // 检查是否有 @ComponentScan 注解
                if (beanType.isAnnotationPresent(ComponentScan.class)) {
                    ComponentScan componentScan = beanType.getAnnotation(ComponentScan.class);
                    extractBasePackages(componentScan, beanType);
                }
            }
            
            // 方法2：如果方法1没找到，尝试扫描类路径查找 @ComponentScan 注解的类
            // 注意：这需要 ApplicationContext 已经扫描过类，所以主要依赖方法1
            
            // 如果没有找到 @ComponentScan，使用默认值
            if (basePackages.isEmpty()) {
                log.debug("No @ComponentScan found, using default package: com");
                basePackages.add("com");
            } else {
                log.info("✅ Found @ComponentScan configuration with {} base packages: {}", 
                    basePackages.size(), basePackages);
            }
            
        } catch (Exception e) {
            log.warn("Failed to extract @ComponentScan configuration, using default: {}", e.getMessage());
            basePackages.add("com");
        }
    }
    
    
    /**
     * 提取基础包路径
     */
    private void extractBasePackages(@NotNull ComponentScan componentScan, @NotNull Class<?> configClass) {
        String[] basePackagesArray = componentScan.basePackages();
        Class<?>[] basePackageClasses = componentScan.basePackageClasses();
        
        // 1. 从 basePackages 提取
        if (basePackagesArray.length > 0) {
            for (String pkg : basePackagesArray) {
                if (pkg != null && !pkg.isEmpty()) {
                    basePackages.add(pkg);
                }
            }
        }
        
        // 2. 从 basePackageClasses 提取
        if (basePackageClasses.length > 0) {
            for (Class<?> clazz : basePackageClasses) {
                String pkg = clazz.getPackage() != null ? clazz.getPackage().getName() : null;
                if (pkg != null && !pkg.isEmpty()) {
                    basePackages.add(pkg);
                }
            }
        }
        
        // 3. 如果都没有指定，使用配置类所在的包
        if (basePackagesArray.length == 0 && basePackageClasses.length == 0) {
            String pkg = configClass.getPackage() != null ? configClass.getPackage().getName() : null;
            if (pkg != null && !pkg.isEmpty()) {
                basePackages.add(pkg);
            }
        }
    }
    
    /**
     * 获取所有基础包路径
     */
    @NotNull
    public List<String> getBasePackages() {
        return new ArrayList<>(basePackages);
    }
    
    /**
     * 获取第一个基础包路径（用于向后兼容）
     */
    @NotNull
    public String getFirstBasePackage() {
        return basePackages.isEmpty() ? "com" : basePackages.get(0);
    }
    
    /**
     * 检查是否配置了组件扫描
     */
    public boolean isConfigured() {
        return !basePackages.isEmpty();
    }
}
