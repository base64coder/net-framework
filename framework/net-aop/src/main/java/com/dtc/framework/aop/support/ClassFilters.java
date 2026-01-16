package com.dtc.framework.aop.support;

import com.dtc.framework.aop.ClassFilter;

/**
 * 类过滤器工具类
 * 
 * 提供类过滤器的组合操作（交集、并集等）
 * 
 * 参考 Spring Framework 的 ClassFilters 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ClassFilters {
    
    /**
     * 创建交集过滤器
     * 只有当所有过滤器都匹配时，才返回 true
     * 
     * @param filters 过滤器数组
     * @return 交集过滤器
     */
    public static ClassFilter intersection(ClassFilter... filters) {
        return new ClassFilter() {
            @Override
            public boolean matches(Class<?> clazz) {
                for (ClassFilter filter : filters) {
                    if (!filter.matches(clazz)) {
                        return false;
                    }
                }
                return true;
            }
        };
    }
    
    /**
     * 创建并集过滤器
     * 只要有一个过滤器匹配，就返回 true
     * 
     * @param filters 过滤器数组
     * @return 并集过滤器
     */
    public static ClassFilter union(ClassFilter... filters) {
        return new ClassFilter() {
            @Override
            public boolean matches(Class<?> clazz) {
                for (ClassFilter filter : filters) {
                    if (filter.matches(clazz)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }
}
