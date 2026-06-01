package com.dtc.core.network.mqtt.subscription;

import com.dtc.api.annotations.NotNull;

/**
 * MQTT 主题匹配器
 * 
 * 支持 MQTT 主题匹配规则：
 * - 精确匹配
 * - 单级通配符 (+)
 * - 多级通配符 (#)
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class TopicMatcher {
    
    /**
     * 检查主题是否匹配主题过滤器
     * 
     * MQTT 主题匹配规则：
     * - 主题名称和过滤器必须逐级匹配
     * - '+' 匹配单个主题级别
     * - '#' 匹配零个或多个主题级别（必须是最后一个字符）
     * 
     * @param topicFilter 主题过滤器（可能包含通配符）
     * @param topicName 主题名称（不包含通配符）
     * @return 如果匹配返回 true，否则返回 false
     */
    public static boolean matches(@NotNull String topicFilter, @NotNull String topicName) {
        String[] filterLevels = topicFilter.split("/");
        String[] topicLevels = topicName.split("/");
        
        int filterIndex = 0;
        int topicIndex = 0;
        
        while (filterIndex < filterLevels.length && topicIndex < topicLevels.length) {
            String filterLevel = filterLevels[filterIndex];
            String topicLevel = topicLevels[topicIndex];
            
            // 多级通配符 # 必须匹配到末尾
            if ("#".equals(filterLevel)) {
                // # 必须是最后一个级别
                if (filterIndex == filterLevels.length - 1) {
                    return true; // 匹配所有剩余级别
                } else {
                    return false; // # 后面不能有其他级别
                }
            }
            
            // 单级通配符 + 匹配任意一个级别
            if ("+".equals(filterLevel)) {
                filterIndex++;
                topicIndex++;
                continue;
            }
            
            // 精确匹配
            if (filterLevel.equals(topicLevel)) {
                filterIndex++;
                topicIndex++;
                continue;
            }
            
            // 不匹配
            return false;
        }
        
        // 检查是否都匹配完毕
        // 如果过滤器以 # 结尾，已经在上面的循环中处理
        // 如果过滤器以 + 结尾，需要检查是否还有主题级别
        if (filterIndex < filterLevels.length) {
            // 过滤器还有剩余级别
            if (filterIndex == filterLevels.length - 1 && "#".equals(filterLevels[filterIndex])) {
                return true; // 最后一个级别是 #，匹配成功
            }
            return false; // 过滤器还有剩余级别，但主题已结束
        }
        
        if (topicIndex < topicLevels.length) {
            // 主题还有剩余级别，但过滤器已结束
            return false;
        }
        
        // 都匹配完毕
        return true;
    }
    
    /**
     * 验证主题过滤器是否有效
     * 
     * @param topicFilter 主题过滤器
     * @return 如果有效返回 true，否则返回 false
     */
    public static boolean isValidTopicFilter(@NotNull String topicFilter) {
        if (topicFilter.isEmpty()) {
            return false;
        }
        
        String[] levels = topicFilter.split("/");
        
        for (int i = 0; i < levels.length; i++) {
            String level = levels[i];
            
            // 检查多级通配符 #
            if ("#".equals(level)) {
                // # 必须是最后一个级别
                if (i != levels.length - 1) {
                    return false;
                }
                // # 不能单独存在，前面必须有 /
                if (i == 0 && topicFilter.startsWith("#")) {
                    return true; // # 单独作为过滤器是允许的
                }
            }
            
            // 检查是否包含多个 #
            if (level.contains("#") && !"#".equals(level)) {
                return false; // # 不能与其他字符混合
            }
            
            // 检查是否包含多个 +
            if (level.contains("+") && !"+".equals(level)) {
                return false; // + 不能与其他字符混合
            }
        }
        
        return true;
    }
    
    /**
     * 验证主题名称是否有效
     * 
     * @param topicName 主题名称
     * @return 如果有效返回 true，否则返回 false
     */
    public static boolean isValidTopicName(@NotNull String topicName) {
        if (topicName.isEmpty()) {
            return false;
        }
        
        // 主题名称不能包含通配符
        if (topicName.contains("#") || topicName.contains("+")) {
            return false;
        }
        
        return true;
    }

    /**
     * MQTT §4.7.2：以 {@code $} 开头的主题名/过滤器为 Server 保留；客户端订阅需拒绝（SUBACK 0x80）。
     */
    public static boolean isReservedForServer(@NotNull String topicFilterOrName) {
        return topicFilterOrName.startsWith("$");
    }

    /**
     * 客户端是否允许订阅该过滤器（不含 {@code $} 保留前缀且语法合法）。
     */
    public static boolean isClientSubscriptionAllowed(@NotNull String topicFilter) {
        return isValidTopicFilter(topicFilter) && !isReservedForServer(topicFilter);
    }
}
