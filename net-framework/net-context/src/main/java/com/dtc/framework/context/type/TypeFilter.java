package com.dtc.framework.context.type;

import com.dtc.framework.context.type.classreading.MetadataReader;

/**
 * 类型过滤器接口
 * 用于在类扫描过程中过滤类
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface TypeFilter {
    
    /**
     * 判断是否匹配
     * 
     * @param metadataReader 元数据读取器（包含类的元数据，未加载类）
     * @return true 表示匹配，false 表示不匹配
     */
    boolean match(MetadataReader metadataReader);
}
