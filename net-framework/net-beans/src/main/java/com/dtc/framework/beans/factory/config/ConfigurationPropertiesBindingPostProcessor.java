package com.dtc.framework.beans.factory.config;

import java.lang.reflect.Field;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.annotation.ConfigurationProperties;
import com.dtc.framework.beans.exception.BeansException;
import com.dtc.framework.beans.factory.BeanPostProcessor;

/**
 * 配置属性绑定处理器
 * 支撑特性 9 (配置绑定)
 */
public class ConfigurationPropertiesBindingPostProcessor implements BeanPostProcessor {
    private static final Logger log = LoggerFactory.getLogger(ConfigurationPropertiesBindingPostProcessor.class);
    
    private StringValueResolver valueResolver;
    
    public void setEmbeddedValueResolver(StringValueResolver resolver) {
        this.valueResolver = resolver;
    }
    
    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (valueResolver == null) {
            return bean;
        }
        
        Class<?> beanClass = bean.getClass();
        
        if (!beanClass.isAnnotationPresent(ConfigurationProperties.class)) {
            return bean;
        }
        
        ConfigurationProperties configProps = beanClass.getAnnotation(ConfigurationProperties.class);
        String prefix = configProps.prefix();
        if (!prefix.isEmpty() && !prefix.endsWith(".")) {
            prefix = prefix + ".";
        }
        
        // 绑定属性
        bindProperties(bean, beanClass, prefix);
        
        return bean;
    }
    
    private void bindProperties(Object bean, Class<?> clazz, String prefix) {
        while (clazz != null && clazz != Object.class) {
            for (Field field : clazz.getDeclaredFields()) {
                try {
                    field.setAccessible(true);
                    String fieldName = field.getName();
                    String propertyKey = prefix + fieldName;
                    Class<?> fieldType = field.getType();
                    
                    // 检查是否是嵌套对象（非基本类型、非 String、非集合）
                    if (isNestedObject(fieldType)) {
                        // 处理嵌套对象
                        Object nestedBean = com.dtc.framework.beans.factory.bytecode.ReflectionUtils.getField(bean, field);
                        if (nestedBean == null) {
                            // 如果嵌套对象为 null，尝试创建实例
                            try {
                                nestedBean = com.dtc.framework.beans.factory.bytecode.ReflectionUtils.newInstance(fieldType);
                                com.dtc.framework.beans.factory.bytecode.ReflectionUtils.setField(bean, field, nestedBean);
                            } catch (Exception e) {
                                log.debug("Cannot create nested object for field {}: {}", fieldName, e.getMessage());
                                continue;
                            }
                        }
                        
                        // 递归绑定嵌套对象的属性
                        String nestedPrefix = propertyKey + ".";
                        bindProperties(nestedBean, fieldType, nestedPrefix);
                    } else {
                        // 处理简单类型
                        String resolved = valueResolver.resolveStringValue("${" + propertyKey + "}");
                        
                        if (resolved != null && !resolved.equals("${" + propertyKey + "}")) {
                            Object convertedValue = convertValue(resolved, fieldType);
                            com.dtc.framework.beans.factory.bytecode.ReflectionUtils.setField(bean, field, convertedValue);
                        }
                    }
                } catch (Exception e) {
                    log.debug("Failed to bind property {} to field {}", prefix + field.getName(), field.getName(), e);
                }
            }
            clazz = clazz.getSuperclass();
        }
    }
    
    /**
     * 判断是否是嵌套对象类型
     */
    private boolean isNestedObject(Class<?> type) {
        // 基本类型和包装类
        if (type.isPrimitive() || 
            type == String.class ||
            type == Integer.class ||
            type == Long.class ||
            type == Boolean.class ||
            type == Double.class ||
            type == Float.class ||
            type == Byte.class ||
            type == Short.class ||
            type == Character.class) {
            return false;
        }
        
        // 集合类型
        if (java.util.Collection.class.isAssignableFrom(type) ||
            java.util.Map.class.isAssignableFrom(type) ||
            type.isArray()) {
            return false;
        }
        
        // 其他类型视为嵌套对象
        return true;
    }
    
    private Object convertValue(String value, Class<?> targetType) {
        if (targetType == String.class) {
            return value;
        } else if (targetType == int.class || targetType == Integer.class) {
            return Integer.parseInt(value);
        } else if (targetType == long.class || targetType == Long.class) {
            return Long.parseLong(value);
        } else if (targetType == boolean.class || targetType == Boolean.class) {
            return Boolean.parseBoolean(value);
        } else if (targetType == double.class || targetType == Double.class) {
            return Double.parseDouble(value);
        } else if (targetType == float.class || targetType == Float.class) {
            return Float.parseFloat(value);
        }
        return value;
    }
}

