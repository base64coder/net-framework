package com.dtc.framework.aop.support;

import com.dtc.framework.aop.ClassFilter;

/**
 * 类型模式类过滤器
 * 
 * 根据 AspectJ 类型模式表达式过滤类
 * 
 * 参考 Spring Framework 的 TypePatternClassFilter 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class TypePatternClassFilter implements ClassFilter {
    
    private final String typePattern;
    
    /**
     * 创建类型模式类过滤器
     * 
     * @param typePattern AspectJ 类型模式表达式
     *                   例如："com.xyz.service.*+" 表示 com.xyz.service 包及其子包下的所有类型
     */
    public TypePatternClassFilter(String typePattern) {
        this.typePattern = typePattern;
    }
    
    @Override
    public boolean matches(Class<?> clazz) {
        // 简化实现：使用类名匹配
        // 实际应该使用 AspectJ 的类型模式匹配器
        String className = clazz.getName();
        
        // 处理通配符模式
        if (typePattern.endsWith("+")) {
            // 处理 "com.xyz.service.*+" 模式
            String basePattern = typePattern.substring(0, typePattern.length() - 1);
            if (basePattern.endsWith(".*")) {
                String basePackage = basePattern.substring(0, basePattern.length() - 2);
                return className.startsWith(basePackage + ".");
            } else if (basePattern.endsWith("*")) {
                String basePackage = basePattern.substring(0, basePattern.length() - 1);
                return className.startsWith(basePackage);
            }
        } else if (typePattern.contains("*")) {
            // 处理通配符模式
            String pattern = typePattern.replace(".", "\\.").replace("*", ".*");
            return className.matches(pattern);
        } else {
            // 精确匹配
            return className.equals(typePattern);
        }
        
        return false;
    }
    
    /**
     * 获取类型模式
     */
    public String getTypePattern() {
        return typePattern;
    }
}
