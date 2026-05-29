package com.dtc.core.bootstrap.scan;

import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.ioc.Component;
import com.dtc.annotations.ioc.Repository;
import com.dtc.annotations.ioc.Service;
import com.dtc.annotations.web.RestController;
import com.dtc.api.annotations.NotNull;
import com.google.inject.Injector;

/**
 * 组件扫描器
 * 扫描指定包下的所有类，查找并注册@RestController等注解的类
 * 提供基于注解的组件自动发现和注册功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ComponentScanner {

    private static final Logger log = LoggerFactory.getLogger(ComponentScanner.class);

    /**
     * 扫描指定包下的所有类
     * 
     * @param basePackage 基础包名
     * @return 类列表
     */
    @NotNull
    public static List<Class<?>> scanClasses(@NotNull String basePackage) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = ComponentScanner.class.getClassLoader();
        }
        return scanClasses(basePackage, classLoader);
    }

    /**
     * 使用指定 {@link ClassLoader} 扫描包（扩展 JAR 需用扩展 ClassLoader）。
     */
    @NotNull
    public static List<Class<?>> scanClasses(@NotNull String basePackage, @NotNull ClassLoader classLoader) {
        List<Class<?>> classes = new ArrayList<>();
        
        try {
            String packagePath = basePackage.replace('.', '/');
            Enumeration<URL> resources = classLoader.getResources(packagePath);
            
            while (resources.hasMoreElements()) {
                URL resource = resources.nextElement();
                String protocol = resource.getProtocol();
                
                if ("file".equals(protocol)) {
                    File directory = new File(resource.getFile());
                    scanDirectory(directory, basePackage, classLoader, classes);
                } else if ("jar".equals(protocol)) {
                    scanJarFile(resource, basePackage, classLoader, classes);
                }
            }
            
        } catch (Exception e) {
            log.error("Failed to scan classes in package: {}", basePackage, e);
        }
        
        return classes;
    }

    /**
     * 扫描目录
     */
    private static void scanDirectory(
            @NotNull File directory,
            @NotNull String packageName,
            @NotNull ClassLoader classLoader,
            @NotNull List<Class<?>> classes) {
        if (!directory.exists() || !directory.isDirectory()) {
            return;
        }
        
        File[] files = directory.listFiles();
        if (files == null) {
            return;
        }
        
        for (File file : files) {
            if (file.isDirectory()) {
                // 递归扫描子目录
                scanDirectory(file, packageName + "." + file.getName(), classLoader, classes);
            } else if (file.getName().endsWith(".class")) {
                // 加载类
                String className = packageName + '.' + file.getName().substring(0, file.getName().length() - 6);
                try {
                    Class<?> clazz = Class.forName(className, false, classLoader);
                    classes.add(clazz);
                } catch (ClassNotFoundException e) {
                    log.warn("Failed to load class: {} - Class not found. Please check if the class is in the classpath.", className, e);
                } catch (ClassFormatError e) {
                    log.error("Failed to load class: {} - Class file is corrupted. Please clean and rebuild the project (mvn clean install). File: {}", 
                        className, file.getAbsolutePath(), e);
                    // 不添加到classes列表，但继续处理其他类
                } catch (NoClassDefFoundError e) {
                    log.warn("Failed to load class: {} - Class definition not found. Missing dependency?", className, e);
                } catch (LinkageError e) {
                    log.error("Failed to load class: {} - Linkage error. Possible classloader or version mismatch. File: {}", 
                        className, file.getAbsolutePath(), e);
                }
            }
        }
    }

    /**
     * 通过 Guice {@link Injector} 扫描并获取组件实例（@RestController、@Service、@Repository、@Component）。
     */
    @NotNull
    public static Map<String, Object> scanControllersFromInjector(@NotNull Injector injector, @NotNull String basePackage) {
        Map<String, Object> components = new ConcurrentHashMap<>();

        try {
            List<Class<?>> classes = scanClasses(basePackage);

            for (Class<?> clazz : classes) {
                if (clazz.isAnnotationPresent(RestController.class) ||
                        clazz.isAnnotationPresent(Service.class) ||
                        clazz.isAnnotationPresent(Repository.class) ||
                        clazz.isAnnotationPresent(Component.class)) {
                    try {
                        Object instance = injector.getInstance(clazz);
                        if (instance != null) {
                            String beanName = toBeanName(clazz.getSimpleName());
                            components.put(beanName, instance);

                            if (clazz.isAnnotationPresent(RestController.class)) {
                                log.debug("Found controller: {} -> {}", beanName, clazz.getName());
                            } else if (clazz.isAnnotationPresent(Service.class)) {
                                log.debug("Found service: {} -> {}", beanName, clazz.getName());
                            } else if (clazz.isAnnotationPresent(Repository.class)) {
                                log.debug("Found repository: {} -> {}", beanName, clazz.getName());
                            } else {
                                log.debug("Found component: {} -> {}", beanName, clazz.getName());
                            }
                        }
                    } catch (Exception e) {
                        log.debug("Failed to get instance of {} from injector: {}", clazz.getName(), e.getMessage());
                    }
                }
            }

        } catch (Exception e) {
            log.error("Failed to scan components from Injector", e);
        }

        return components;
    }

    /**
     * 扫描JAR文件
     */
    private static void scanJarFile(
            @NotNull URL jarUrl,
            @NotNull String basePackage,
            @NotNull ClassLoader classLoader,
            @NotNull List<Class<?>> classes) {
        try {
            JarURLConnection jarConnection = (JarURLConnection) jarUrl.openConnection();
            JarFile jarFile = jarConnection.getJarFile();
            
            String packagePath = basePackage.replace('.', '/');
            Enumeration<JarEntry> entries = jarFile.entries();
            
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String entryName = entry.getName();
                
                // 检查是否是类文件且在指定包下
                if (entryName.endsWith(".class") && entryName.startsWith(packagePath)) {
                    // 转换为类名
                    String className = entryName.replace('/', '.').substring(0, entryName.length() - 6);
                    try {
                        Class<?> clazz = Class.forName(className, false, classLoader);
                        classes.add(clazz);
                        //log.debug("Found class in JAR: {}", className);
                    } catch (ClassNotFoundException e) {
                        log.warn("Failed to load class from JAR: {}", className, e);
                    } catch (NoClassDefFoundError e) {
                        log.debug("Class definition not found (likely a dependency issue): {}", className);
                    }
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan JAR file: {}", jarUrl, e);
        }
    }

    /**
     * 转换为Bean名称，首字母小写
     */
    @NotNull
    private static String toBeanName(@NotNull String className) {
        if (className.isEmpty()) {
            return className;
        }
        return Character.toLowerCase(className.charAt(0)) + className.substring(1);
    }
}
