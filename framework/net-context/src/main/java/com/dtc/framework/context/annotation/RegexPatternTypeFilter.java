package com.dtc.framework.context.annotation;

import java.util.regex.Pattern;

import com.dtc.framework.context.type.TypeFilter;
import com.dtc.framework.context.type.classreading.MetadataReader;

/**
 * 基于正则表达式的类型过滤器
 * 使用正则表达式匹配类名
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class RegexPatternTypeFilter implements TypeFilter {
    
    private final Pattern pattern;
    
    public RegexPatternTypeFilter(String pattern) {
        this.pattern = Pattern.compile(pattern);
    }
    
    @Override
    public boolean match(MetadataReader metadataReader) {
        String className = metadataReader.getClassMetadata().getClassName();
        return pattern.matcher(className).matches();
    }
}
