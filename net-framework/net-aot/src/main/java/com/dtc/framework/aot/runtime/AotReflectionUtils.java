package com.dtc.framework.aot.runtime;

import com.dtc.framework.beans.factory.bytecode.BeanInstantiator;
import com.dtc.framework.beans.factory.bytecode.FieldAccessor;
import com.dtc.framework.beans.factory.bytecode.MethodInvoker;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AOT 反射工具类
 * 优先使用编译时生成的访问器，如果不存在则降级到运行时生成
 * 
 * 与 ReflectionUtils 配合使用，提供 AOT 优化支持
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class AotReflectionUtils {
    
    private static final Map<String, BeanInstantiator> aotInstantiatorCache = new ConcurrentHashMap<>();
    private static final Map<String, FieldAccessor> aotFieldAccessorCache = new ConcurrentHashMap<>();
    private static final Map<String, MethodInvoker> aotMethodInvokerCache = new ConcurrentHashMap<>();
    
    private static boolean metadataLoaded = false;
    
    /**
     * 尝试获取 AOT 生成的 BeanInstantiator
     * 
     * @param clazz 目标类
     * @return BeanInstantiator，如果不存在则返回 null
     */
    public static BeanInstantiator getAotInstantiator(Class<?> clazz) {
        loadMetadataIfNeeded();
        
        String key = clazz.getName();
        return aotInstantiatorCache.computeIfAbsent(key, className -> {
            try {
                String packageName = getPackageName(className);
                String simpleName = clazz.getSimpleName();
                String aotClassName = packageName + ".aot." + simpleName + "Instantiator";
                
                Class<?> aotClass = Class.forName(aotClassName);
                return (BeanInstantiator) aotClass.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                // AOT 类不存在，返回 null，降级到运行时生成
                return null;
            }
        });
    }
    
    /**
     * 尝试获取 AOT 生成的 FieldAccessor
     * 
     * @param field 字段
     * @return FieldAccessor，如果不存在则返回 null
     */
    public static FieldAccessor getAotFieldAccessor(Field field) {
        loadMetadataIfNeeded();
        
        String key = field.getDeclaringClass().getName() + "." + field.getName();
        return aotFieldAccessorCache.computeIfAbsent(key, k -> {
            try {
                Class<?> declaringClass = field.getDeclaringClass();
                String packageName = getPackageName(declaringClass.getName());
                String simpleName = declaringClass.getSimpleName();
                String aotClassName = packageName + ".aot." + simpleName + "_" + field.getName() + "FieldAccessor";
                
                Class<?> aotClass = Class.forName(aotClassName);
                return (FieldAccessor) aotClass.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                // AOT 类不存在，返回 null，降级到运行时生成
                return null;
            }
        });
    }
    
    /**
     * 尝试获取 AOT 生成的 MethodInvoker
     * 
     * @param method 方法
     * @return MethodInvoker，如果不存在则返回 null
     */
    public static MethodInvoker getAotMethodInvoker(Method method) {
        loadMetadataIfNeeded();
        
        String key = method.getDeclaringClass().getName() + "." + method.getName();
        return aotMethodInvokerCache.computeIfAbsent(key, k -> {
            try {
                Class<?> declaringClass = method.getDeclaringClass();
                String packageName = getPackageName(declaringClass.getName());
                String simpleName = declaringClass.getSimpleName();
                String aotClassName = packageName + ".aot." + simpleName + "_" + method.getName() + "MethodInvoker";
                
                Class<?> aotClass = Class.forName(aotClassName);
                return (MethodInvoker) aotClass.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                // AOT 类不存在，返回 null，降级到运行时生成
                return null;
            }
        });
    }
    
    /**
     * 加载 AOT 元数据索引
     */
    private static void loadMetadataIfNeeded() {
        if (metadataLoaded) {
            return;
        }
        
        synchronized (AotReflectionUtils.class) {
            if (metadataLoaded) {
                return;
            }
            
            try {
                InputStream is = AotReflectionUtils.class.getClassLoader()
                    .getResourceAsStream("META-INF/dtc-reflection-metadata.index");
                
                if (is != null) {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            // 解析元数据索引
                            String[] parts = line.split("\\|");
                            if (parts.length >= 4) {
                                String className = parts[0];
                                // 可以在这里预加载一些信息
                            }
                        }
                    }
                }
            } catch (Exception e) {
                // 忽略错误，继续使用运行时生成
            }
            
            metadataLoaded = true;
        }
    }
    
    private static String getPackageName(String className) {
        int lastDot = className.lastIndexOf('.');
        return lastDot > 0 ? className.substring(0, lastDot) : "";
    }
}

