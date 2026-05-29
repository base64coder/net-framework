package com.dtc.core.bootstrap.scan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.context.ComponentScan;
import com.dtc.api.annotations.NotNull;
import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;

/**
 * 组件扫描配置：从 Guice {@link Injector} 已绑定实例上查找 {@link ComponentScan}，提取扫描包。
 */
public class ComponentScanConfig {

    private static final Logger log = LoggerFactory.getLogger(ComponentScanConfig.class);

    private final @NotNull Injector injector;
    private final @NotNull List<String> basePackages;

    public ComponentScanConfig(@NotNull Injector injector) {
        this.injector = injector;
        this.basePackages = new ArrayList<>();
        extractComponentScanConfig();
    }

    private void extractComponentScanConfig() {
        try {
            // 仅检查绑定类型上的 @ComponentScan，避免 getBeansOfType(Object.class) 急切实例化全部单例
            for (Map.Entry<Key<?>, Binding<?>> entry : injector.getAllBindings().entrySet()) {
                Class<?> raw = entry.getKey().getTypeLiteral().getRawType();
                if (Provider.class.equals(raw)) {
                    continue;
                }
                if (raw.isAnnotationPresent(ComponentScan.class)) {
                    ComponentScan componentScan = raw.getAnnotation(ComponentScan.class);
                    extractBasePackages(componentScan, raw);
                }
            }

            if (basePackages.isEmpty()) {
                log.debug("No @ComponentScan found, using default package: com");
                basePackages.add("com");
            } else {
                log.info("Found @ComponentScan configuration with {} base packages: {}",
                        basePackages.size(), basePackages);
            }

        } catch (Exception e) {
            log.warn("Failed to extract @ComponentScan configuration, using default: {}", e.getMessage());
            basePackages.add("com");
        }
    }

    private void extractBasePackages(@NotNull ComponentScan componentScan, @NotNull Class<?> configClass) {
        String[] basePackagesArray = componentScan.basePackages();
        Class<?>[] basePackageClasses = componentScan.basePackageClasses();

        if (basePackagesArray.length > 0) {
            for (String pkg : basePackagesArray) {
                if (pkg != null && !pkg.isEmpty()) {
                    basePackages.add(pkg);
                }
            }
        }

        if (basePackageClasses.length > 0) {
            for (Class<?> clazz : basePackageClasses) {
                String pkg = clazz.getPackage() != null ? clazz.getPackage().getName() : null;
                if (pkg != null && !pkg.isEmpty()) {
                    basePackages.add(pkg);
                }
            }
        }

        if (basePackagesArray.length == 0 && basePackageClasses.length == 0) {
            String pkg = configClass.getPackage() != null ? configClass.getPackage().getName() : null;
            if (pkg != null && !pkg.isEmpty()) {
                basePackages.add(pkg);
            }
        }
    }

    @NotNull
    public List<String> getBasePackages() {
        return new ArrayList<>(basePackages);
    }

    @NotNull
    public String getFirstBasePackage() {
        return basePackages.isEmpty() ? "com" : basePackages.get(0);
    }

    public boolean isConfigured() {
        return !basePackages.isEmpty();
    }
}
