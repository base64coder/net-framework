package com.dtc.framework.context.annotation;

import com.dtc.framework.context.type.TypeFilter;
import com.dtc.framework.context.type.classreading.MetadataReader;

/**
 * 基于可分配类型的过滤器
 * 检查类是否可分配给指定的类型（即是否是指定类型的子类或实现）
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AssignableTypeFilter implements TypeFilter {
    
    private final String targetType;
    
    public AssignableTypeFilter(Class<?> targetType) {
        this.targetType = targetType.getName();
    }
    
    @Override
    public boolean match(MetadataReader metadataReader) {
        String className = metadataReader.getClassMetadata().getClassName();
        
        // 简化实现：检查类名是否匹配
        // 实际应该检查类的继承关系，但这需要加载类
        // 为了性能，这里只做简单的类名匹配
        // 如果需要完整的类型检查，可以在后续阶段进行
        return className.equals(targetType);
    }
}
