package com.dtc.framework.beans.context;

import java.lang.reflect.AnnotatedElement;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.annotation.Condition;
import com.dtc.framework.beans.annotation.Profile;

/**
 * Profile 条件实现
 * 检查指定的 Profile 是否激活
 * 
 * 支持：
 * - 多个 Profile（OR 逻辑）
 * - 否定表达式（!profile）
 * - 默认 Profile
 * 
 * 参考 Spring Framework 的 ProfileCondition 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ProfileCondition implements Condition {
    
    private static final Logger log = LoggerFactory.getLogger(ProfileCondition.class);
    
    @Override
    public boolean matches(ConditionContext context, AnnotatedElement metadata) {
        if (context.getEnvironment() == null) {
            log.debug("No Environment available, accepting profile condition");
            return true;
        }
        
        if (!metadata.isAnnotationPresent(Profile.class)) {
            // 没有 @Profile 注解，默认接受
            return true;
        }
        
        Profile profile = metadata.getAnnotation(Profile.class);
        String[] profileNames = profile.value();
        
        if (profileNames == null || profileNames.length == 0) {
            log.debug("No profiles specified in @Profile, accepting");
            return true;
        }
        
        boolean matches = context.getEnvironment().acceptsProfiles(profileNames);
        log.debug("Profile condition check for {}: {}", 
            String.join(",", profileNames), matches ? "MATCHED" : "NOT MATCHED");
        
        return matches;
    }
}

