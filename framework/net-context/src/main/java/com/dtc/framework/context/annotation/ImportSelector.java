package com.dtc.framework.context.annotation;

/**
 * 导入选择器
 * 用于动态选择要导入的配置类
 * 
 * 使用方式：
 * <pre class="code">
 * &#064;Configuration
 * &#064;Import(MyImportSelector.class)
 * public class AppConfig {
 * }
 * 
 * public class MyImportSelector implements ImportSelector {
 *     &#064;Override
 *     public String[] selectImports(AnnotationMetadata importingClassMetadata) {
 *         return new String[] {
 *             "com.example.Config1",
 *             "com.example.Config2"
 *         };
 *     }
 * }
 * </pre>
 * 
 * 参考 Spring Framework 的 ImportSelector 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ImportSelector {
    
    /**
     * 选择要导入的配置类
     * 
     * @param importingClassMetadata 导入类的元数据
     * @return 要导入的配置类名称数组
     */
    String[] selectImports(com.dtc.framework.context.type.AnnotationMetadata importingClassMetadata);
    
    /**
     * 返回一个类名过滤器，用于过滤导入的类
     * 默认返回 null，表示不过滤
     * 
     * @return 类名过滤器，或 null
     */
    default java.util.function.Predicate<String> getExclusionFilter() {
        return null;
    }
}
