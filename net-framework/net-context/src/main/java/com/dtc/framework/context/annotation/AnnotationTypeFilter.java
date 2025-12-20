package com.dtc.framework.context.annotation;

import com.dtc.framework.context.type.TypeFilter;
import com.dtc.framework.context.type.classreading.MetadataReader;

/**
 * 基于注解的类型过滤器
 * 检查类是否有指定的注解
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class AnnotationTypeFilter implements TypeFilter {
    
    private final String annotationType;
    private final boolean considerMetaAnnotations;
    
    public AnnotationTypeFilter(Class<?> annotationType) {
        this(annotationType, false);
    }
    
    public AnnotationTypeFilter(Class<?> annotationType, boolean considerMetaAnnotations) {
        this.annotationType = annotationType.getName();
        this.considerMetaAnnotations = considerMetaAnnotations;
    }
    
    @Override
    public boolean match(MetadataReader metadataReader) {
        if (considerMetaAnnotations) {
            return metadataReader.getAnnotationMetadata().hasMetaAnnotation(annotationType);
        } else {
            return metadataReader.getAnnotationMetadata().hasAnnotation(annotationType);
        }
    }
}
