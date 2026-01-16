package com.dtc.framework.context.type.classreading;

import java.lang.annotation.Annotation;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.dtc.framework.context.type.AnnotationMetadata;

/**
 * 简单的注解元数据实现
 * 基于反射读取类的注解信息
 * 
 * 注意：这个实现会加载类，主要用于简化场景
 * 生产环境应该使用 ASM 读取，避免加载类
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class SimpleAnnotationMetadata implements AnnotationMetadata {
    
    private final Class<?> clazz;
    private final Set<String> annotationTypes;
    private final Map<String, Map<String, Object>> annotationAttributes;
    
    public SimpleAnnotationMetadata(Class<?> clazz) {
        this.clazz = clazz;
        this.annotationTypes = new HashSet<>();
        this.annotationAttributes = new HashMap<>();
        
        // 读取所有注解
        for (Annotation annotation : clazz.getAnnotations()) {
            String annotationName = annotation.annotationType().getName();
            annotationTypes.add(annotationName);
            
            // 读取注解属性
            Map<String, Object> attributes = new HashMap<>();
            try {
                for (java.lang.reflect.Method method : annotation.annotationType().getDeclaredMethods()) {
                    if (method.getParameterCount() == 0) {
                        Object value = method.invoke(annotation);
                        attributes.put(method.getName(), value);
                    }
                }
            } catch (Exception e) {
                // ignore
            }
            annotationAttributes.put(annotationName, attributes);
        }
    }
    
    @Override
    public String getClassName() {
        return clazz.getName();
    }
    
    @Override
    public boolean isInterface() {
        return clazz.isInterface();
    }
    
    @Override
    public boolean isAbstract() {
        return java.lang.reflect.Modifier.isAbstract(clazz.getModifiers());
    }
    
    @Override
    public boolean isConcrete() {
        return !isInterface() && !isAbstract();
    }
    
    @Override
    public boolean isFinal() {
        return java.lang.reflect.Modifier.isFinal(clazz.getModifiers());
    }
    
    @Override
    public boolean hasSuperClass() {
        return clazz.getSuperclass() != null && clazz.getSuperclass() != Object.class;
    }
    
    @Override
    public String getSuperClassName() {
        return clazz.getSuperclass() != null ? clazz.getSuperclass().getName() : null;
    }
    
    @Override
    public String[] getInterfaceNames() {
        Class<?>[] interfaces = clazz.getInterfaces();
        String[] names = new String[interfaces.length];
        for (int i = 0; i < interfaces.length; i++) {
            names[i] = interfaces[i].getName();
        }
        return names;
    }
    
    @Override
    public Set<String> getAnnotationTypes() {
        return annotationTypes;
    }
    
    @Override
    public boolean hasAnnotation(String annotationName) {
        return annotationTypes.contains(annotationName);
    }
    
    @Override
    public boolean hasMetaAnnotation(String metaAnnotationName) {
        for (Annotation annotation : clazz.getAnnotations()) {
            if (hasMetaAnnotation(annotation.annotationType(), metaAnnotationName)) {
                return true;
            }
        }
        return false;
    }
    
    private boolean hasMetaAnnotation(Class<? extends Annotation> annotationType, String metaAnnotationName) {
        for (Annotation metaAnnotation : annotationType.getAnnotations()) {
            if (metaAnnotation.annotationType().getName().equals(metaAnnotationName)) {
                return true;
            }
            // 递归检查
            if (hasMetaAnnotation(metaAnnotation.annotationType(), metaAnnotationName)) {
                return true;
            }
        }
        return false;
    }
    
    @Override
    public Map<String, Object> getAnnotationAttributes(String annotationName) {
        return getAnnotationAttributes(annotationName, false);
    }
    
    @Override
    public Map<String, Object> getAnnotationAttributes(String annotationName, boolean classValuesAsString) {
        Map<String, Object> attributes = annotationAttributes.get(annotationName);
        if (attributes == null) {
            return new HashMap<>();
        }
        
        if (classValuesAsString) {
            Map<String, Object> result = new HashMap<>();
            for (Map.Entry<String, Object> entry : attributes.entrySet()) {
                Object value = entry.getValue();
                if (value instanceof Class) {
                    result.put(entry.getKey(), ((Class<?>) value).getName());
                } else {
                    result.put(entry.getKey(), value);
                }
            }
            return result;
        }
        
        return new HashMap<>(attributes);
    }
    
    @Override
    public Map<String, Map<String, Object>> getAllAnnotationAttributes() {
        return new HashMap<>(annotationAttributes);
    }
    
    @Override
    public boolean hasAnyAnnotation(String... annotationNames) {
        for (String annotationName : annotationNames) {
            if (hasAnnotation(annotationName)) {
                return true;
            }
        }
        return false;
    }
    
    @Override
    public boolean hasAllAnnotations(String... annotationNames) {
        for (String annotationName : annotationNames) {
            if (!hasAnnotation(annotationName)) {
                return false;
            }
        }
        return true;
    }
}
