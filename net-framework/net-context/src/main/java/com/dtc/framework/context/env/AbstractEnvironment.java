package com.dtc.framework.context.env;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import com.dtc.framework.beans.env.Environment;
import com.dtc.framework.beans.env.MutablePropertySources;
import com.dtc.framework.beans.env.PropertySource;

public class AbstractEnvironment implements Environment {
    private final MutablePropertySources propertySources = new MutablePropertySources();
    private final Set<String> activeProfiles = new LinkedHashSet<>();
    private final Set<String> defaultProfiles = new LinkedHashSet<>(Collections.singleton("default"));

    @Override
    public String[] getActiveProfiles() {
        return activeProfiles.toArray(new String[0]);
    }

    @Override
    public String[] getDefaultProfiles() {
        return defaultProfiles.toArray(new String[0]);
    }

    @Override
    public boolean acceptsProfiles(String... profiles) {
        if (profiles == null || profiles.length == 0) {
            return true; // 没有指定 Profile，默认接受
        }
        
        // 如果没有激活的 Profile，使用默认 Profile
        Set<String> effectiveProfiles = activeProfiles.isEmpty() ? defaultProfiles : activeProfiles;
        
        for (String profile : profiles) {
            // 支持否定表达式（!profile）
            boolean negated = profile.startsWith("!");
            String profileName = negated ? profile.substring(1) : profile;
            
            boolean contains = effectiveProfiles.contains(profileName);
            
            if (negated) {
                // 否定表达式：如果 Profile 不存在，则匹配
                if (!contains) {
                    return true;
                }
            } else {
                // 普通表达式：如果 Profile 存在，则匹配
                if (contains) {
                    return true;
                }
            }
        }
        
        return false;
    }
    
    /**
     * 设置激活的 Profile
     * 
     * @param profiles Profile 名称数组
     */
    public void setActiveProfiles(String... profiles) {
        this.activeProfiles.clear();
        if (profiles != null) {
            for (String profile : profiles) {
                if (profile != null && !profile.trim().isEmpty()) {
                    this.activeProfiles.add(profile.trim());
                }
            }
        }
    }
    
    /**
     * 添加激活的 Profile
     * 
     * @param profile Profile 名称
     */
    public void addActiveProfile(String profile) {
        if (profile != null && !profile.trim().isEmpty()) {
            this.activeProfiles.add(profile.trim());
        }
    }
    
    /**
     * 设置默认 Profile
     * 
     * @param profiles Profile 名称数组
     */
    public void setDefaultProfiles(String... profiles) {
        this.defaultProfiles.clear();
        if (profiles != null && profiles.length > 0) {
            for (String profile : profiles) {
                if (profile != null && !profile.trim().isEmpty()) {
                    this.defaultProfiles.add(profile.trim());
                }
            }
        } else {
            // 如果没有指定，使用 "default"
            this.defaultProfiles.add("default");
        }
    }

    @Override
    public boolean containsProperty(String key) {
        return getProperty(key) != null;
    }

    @Override
    public String getProperty(String key) {
        return getProperty(key, String.class);
    }

    @Override
    public String getProperty(String key, String defaultValue) {
        String value = getProperty(key);
        return value != null ? value : defaultValue;
    }

    @Override
    public <T> T getProperty(String key, Class<T> targetType) {
        for (PropertySource<?> source : propertySources) {
            Object value = source.getProperty(key);
            if (value != null) {
                // TODO: ConversionService
                if (targetType.isInstance(value)) {
                    return targetType.cast(value);
                }
                if (targetType == String.class) {
                    return (T) String.valueOf(value);
                }
                // Simple conversions
                if (targetType == Integer.class || targetType == int.class) return (T) Integer.valueOf(value.toString());
                if (targetType == Boolean.class || targetType == boolean.class) return (T) Boolean.valueOf(value.toString());
                if (targetType == Long.class || targetType == long.class) return (T) Long.valueOf(value.toString());
            }
        }
        return null;
    }

    @Override
    public <T> T getProperty(String key, Class<T> targetType, T defaultValue) {
        T value = getProperty(key, targetType);
        return value != null ? value : defaultValue;
    }

    @Override
    public String resolvePlaceholders(String text) {
        if (text == null) return null;
        // Simple ${key} resolution
        // Use a simple StringBuilder loop
        StringBuilder buf = new StringBuilder(text);
        int startIndex = text.indexOf("${");
        while (startIndex != -1) {
            int endIndex = buf.indexOf("}", startIndex + 2);
            if (endIndex != -1) {
                String placeholder = buf.substring(startIndex + 2, endIndex);
                String defaultValue = null;
                int separatorIndex = placeholder.indexOf(":");
                if (separatorIndex != -1) {
                    defaultValue = placeholder.substring(separatorIndex + 1);
                    placeholder = placeholder.substring(0, separatorIndex);
                }
                
                String propVal = getProperty(placeholder);
                if (propVal == null) {
                    propVal = defaultValue;
                }
                
                if (propVal != null) {
                    buf.replace(startIndex, endIndex + 1, propVal);
                    startIndex = buf.indexOf("${", startIndex + propVal.length());
                } else {
                    startIndex = buf.indexOf("${", endIndex + 1);
                }
            } else {
                startIndex = -1;
            }
        }
        return buf.toString();
    }
    
    public MutablePropertySources getPropertySources() {
        return propertySources;
    }
    
}

