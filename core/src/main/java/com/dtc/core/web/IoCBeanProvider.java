package com.dtc.core.web;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.google.inject.Injector;

/**
 * 通过 Guice {@link Injector} 获取 Bean 与扫描信息。
 */
public class IoCBeanProvider implements BeanProvider {

    private static final Logger log = LoggerFactory.getLogger(IoCBeanProvider.class);

    private final @NotNull Injector injector;
    private @Nullable String scanBasePackage;
    private @Nullable Map<String, Object> cachedBeans;

    public IoCBeanProvider(@NotNull Injector injector) {
        this.injector = injector;
        ComponentScanConfig scanConfig = new ComponentScanConfig(injector);
        List<String> basePackages = scanConfig.getBasePackages();
        if (!basePackages.isEmpty()) {
            this.scanBasePackage = basePackages.get(0);
            log.debug("Auto-configured scan base packages from @ComponentScan: {}", basePackages);
        } else {
            this.scanBasePackage = "com";
            log.debug("No @ComponentScan found, using default package: com");
        }
    }

    public IoCBeanProvider(@NotNull Injector injector, @NotNull String scanBasePackage) {
        this.injector = injector;
        this.scanBasePackage = scanBasePackage;
    }

    @Override
    @NotNull
    public <T> Map<String, T> getBeansOfType(@NotNull Class<T> beanType) {
        Map<String, T> beans = new HashMap<>();

        try {
            T bean = injector.getInstance(beanType);
            if (bean != null) {
                beans.put(beanType.getSimpleName(), bean);
            }
        } catch (Exception e) {
            log.debug("No binding found for type: {}", beanType.getName());
        }

        return beans;
    }

    @Override
    @NotNull
    public Map<String, Object> getAllBeans() {
        if (cachedBeans != null) {
            return cachedBeans;
        }

        ComponentScanConfig scanConfig = new ComponentScanConfig(injector);
        List<String> basePackages = scanConfig.getBasePackages();

        if (!basePackages.isEmpty()) {
            cachedBeans = new HashMap<>();
            for (String pkg : basePackages) {
                Map<String, Object> packageBeans = ComponentScanner.scanControllersFromInjector(injector, pkg);
                cachedBeans.putAll(packageBeans);
                log.debug("Scanned package {}: found {} beans", pkg, packageBeans.size());
            }
            log.info("Scanned {} packages, found {} total beans", basePackages.size(), cachedBeans.size());
            return cachedBeans;
        } else if (scanBasePackage != null && !scanBasePackage.isEmpty()) {
            cachedBeans = ComponentScanner.scanControllersFromInjector(injector, scanBasePackage);
            return cachedBeans;
        }

        log.warn("No scan base package specified. Use setScanBasePackage() or pass it to constructor.");
        return new HashMap<>();
    }

    public void setScanBasePackage(@NotNull String scanBasePackage) {
        this.scanBasePackage = scanBasePackage;
        this.cachedBeans = null;
    }

    public void clearCache() {
        this.cachedBeans = null;
    }
}
