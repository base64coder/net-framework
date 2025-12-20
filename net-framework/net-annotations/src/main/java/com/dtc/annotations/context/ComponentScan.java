package com.dtc.annotations.context;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 组件扫描注解
 * 指定要扫描的基础包路径，类似于 Spring 的 @ComponentScan
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ComponentScan {
    
    /**
     * 要扫描的基础包路径数组
     * 如果为空，则从注解所在的类所在的包开始扫描
     * @return 包路径数组
     */
    String[] basePackages() default {};
    
    /**
     * 通过类来指定要扫描的基础包
     * 扫描这些类所在的包
     * @return 类数组
     */
    Class<?>[] basePackageClasses() default {};
    
    /**
     * 是否启用默认过滤器
     * 默认过滤器会扫描 @Component、@Service、@Repository、@RestController 等注解的类
     * @return 是否启用默认过滤器
     */
    boolean useDefaultFilters() default true;
    
    /**
     * 包含的过滤器（用于自定义扫描规则）
     * @return 过滤器数组
     */
    Filter[] includeFilters() default {};
    
    /**
     * 排除的过滤器（用于排除某些类）
     * @return 过滤器数组
     */
    Filter[] excludeFilters() default {};
    
    /**
     * 过滤器注解
     */
    @Target({})
    @Retention(RetentionPolicy.RUNTIME)
    @interface Filter {
        /**
         * 过滤器类型
         */
        FilterType type() default FilterType.ANNOTATION;
        
        /**
         * 过滤器的值（类名或注解类）
         */
        Class<?>[] value() default {};
        
        /**
         * 过滤器的模式（用于正则表达式匹配）
         */
        String[] pattern() default {};
    }
    
    /**
     * 过滤器类型
     */
    enum FilterType {
        /**
         * 基于注解过滤
         */
        ANNOTATION,
        
        /**
         * 基于可分配类型过滤
         */
        ASSIGNABLE_TYPE,
        
        /**
         * 基于正则表达式过滤
         */
        REGEX,
        
        /**
         * 基于自定义过滤器过滤
         */
        CUSTOM
    }
}
