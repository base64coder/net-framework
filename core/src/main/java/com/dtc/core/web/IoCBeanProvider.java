package com.dtc.core.web;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.context.ApplicationContext;

/**
 * IoC Bean提供者
 * 通过IoC容器获取Bean实例和类型信息
 * 如果指定了扫描基础包，则通过ComponentScanner扫描并获取所有已注册的Bean实例
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class IoCBeanProvider implements BeanProvider {

    private static final Logger log = LoggerFactory.getLogger(IoCBeanProvider.class);

    private final @NotNull ApplicationContext applicationContext;
    private @Nullable String scanBasePackage;
    private @Nullable Map<String, Object> cachedBeans;

    /**
     * 从 ApplicationContext 自动提取 @ComponentScan 配置
     */
    public IoCBeanProvider(@NotNull ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
        ComponentScanConfig scanConfig = new ComponentScanConfig(applicationContext);
        // 使用所有配置的包，而不是只使用第一个
        List<String> basePackages = scanConfig.getBasePackages();
        if (!basePackages.isEmpty()) {
            // 如果有多个包，使用第一个作为主要扫描包（向后兼容）
            // 但 getAllBeans() 会扫描所有包
            this.scanBasePackage = basePackages.get(0);
            log.debug("Auto-configured scan base packages from @ComponentScan: {}", basePackages);
        } else {
            this.scanBasePackage = "com";
            log.debug("No @ComponentScan found, using default package: com");
        }
    }

    public IoCBeanProvider(@NotNull ApplicationContext applicationContext, @NotNull String scanBasePackage) {
        this.applicationContext = applicationContext;
        this.scanBasePackage = scanBasePackage;
    }

    @Override
    @NotNull
    public <T> Map<String, T> getBeansOfType(@NotNull Class<T> beanType) {
        Map<String, T> beans = new HashMap<>();
        
        try {
            // 尝试通过IoC容器获取该类型的Bean实例
            T bean = applicationContext.getBean(beanType);
            if (bean != null) {
                beans.put(beanType.getSimpleName(), bean);
            }
        } catch (Exception e) {
            // IoC容器可能没有绑定该类型的Bean，这是正常的
            log.debug("No binding found for type: {}", beanType.getName());
        }
        
        return beans;
    }

    @Override
    @NotNull
    public Map<String, Object> getAllBeans() {
        // 如果缓存存在则直接使用
        if (cachedBeans != null) {
            return cachedBeans;
        }
        
        // 从 @ComponentScan 获取所有配置的包
        ComponentScanConfig scanConfig = new ComponentScanConfig(applicationContext);
        List<String> basePackages = scanConfig.getBasePackages();
        
        // 如果指定了扫描基础包，则通过ComponentScanner扫描并获取所有已注册的Bean实例
        if (!basePackages.isEmpty()) {
            cachedBeans = new HashMap<>();
            // 扫描所有配置的包
            for (String pkg : basePackages) {
                Map<String, Object> packageBeans = ComponentScanner.scanControllersFromApplicationContext(applicationContext, pkg);
                cachedBeans.putAll(packageBeans);
                log.debug("Scanned package {}: found {} beans", pkg, packageBeans.size());
            }
            log.info("✅ Scanned {} packages, found {} total beans", basePackages.size(), cachedBeans.size());
            return cachedBeans;
        } else if (scanBasePackage != null && !scanBasePackage.isEmpty()) {
            // 回退到单个包扫描（向后兼容）
            cachedBeans = ComponentScanner.scanControllersFromApplicationContext(applicationContext, scanBasePackage);
            return cachedBeans;
        }
        
        // 否则返回空map
        log.warn("No scan base package specified. Use setScanBasePackage() or pass it to constructor.");
        return new HashMap<>();
    }

    /**
     * 设置扫描基础包
     */
    public void setScanBasePackage(@NotNull String scanBasePackage) {
        this.scanBasePackage = scanBasePackage;
        this.cachedBeans = null; // 清除缓存
    }

    /**
     * 清除缓存
     */
    public void clearCache() {
        this.cachedBeans = null;
    }
}
