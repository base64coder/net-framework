package com.dtc.framework.context.env;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Properties;

import com.dtc.framework.beans.env.MutablePropertySources;

@SuppressWarnings({"unchecked", "rawtypes"})
public class StandardEnvironment extends AbstractEnvironment {
    public static final String SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME = "systemEnvironment";
    public static final String SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME = "systemProperties";

    public StandardEnvironment() {
        customizePropertySources(getPropertySources());
    }

    protected void customizePropertySources(MutablePropertySources propertySources) {
        propertySources.addLast(new MapPropertySource(SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME, (Map) System.getProperties()));
        propertySources.addLast(new MapPropertySource(SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, (Map) System.getenv()));
        
        // 加载 application.properties
        loadPropertiesConfiguration(propertySources, "application.properties");
        
        // 加载 application.yml（如果存在）
        loadYamlConfiguration(propertySources, "application.yml");
        
        // 加载 profile 特定的配置文件
        // 1. 从系统属性读取
        String activeProfile = System.getProperty("spring.profiles.active");
        if (activeProfile == null || activeProfile.isEmpty()) {
            // 2. 从环境变量读取
            activeProfile = System.getenv("SPRING_PROFILES_ACTIVE");
        }
        if (activeProfile == null || activeProfile.isEmpty()) {
            // 3. 从 application.properties 读取
            String prop = getProperty("spring.profiles.active");
            if (prop != null && !prop.isEmpty()) {
                activeProfile = prop;
            }
        }
        
        // 设置激活的 Profile
        if (activeProfile != null && !activeProfile.isEmpty()) {
            String[] profiles = activeProfile.split(",");
            setActiveProfiles(profiles);
            
            // 加载每个 Profile 的配置文件
            for (String profile : profiles) {
                profile = profile.trim();
                if (!profile.isEmpty()) {
                    loadYamlConfiguration(propertySources, "application-" + profile + ".yml");
                    // 也加载 properties 文件
                    loadPropertiesConfiguration(propertySources, "application-" + profile + ".properties");
                }
            }
        }
    }
    
    /**
     * 加载 YAML 配置文件
     */
    private void loadYamlConfiguration(MutablePropertySources propertySources, String fileName) {
        try {
            InputStream is = getClass().getClassLoader().getResourceAsStream(fileName);
            if (is != null) {
                // 使用反射调用 EnhancedConfigurationService 的 parseYaml 方法（避免直接依赖）
                try {
                    Class<?> enhancedConfigClass = Class.forName(
                        "com.dtc.core.bootstrap.config.EnhancedConfigurationService");
                    java.lang.reflect.Method parseYamlMethod = enhancedConfigClass.getDeclaredMethod(
                        "parseYaml", InputStream.class);
                    parseYamlMethod.setAccessible(true);
                    
                    // 创建临时实例来调用方法（或者使用静态方法）
                    Object tempInstance = enhancedConfigClass.getDeclaredConstructor().newInstance();
                    @SuppressWarnings("unchecked")
                    Map<String, Object> yamlMap = (Map<String, Object>) parseYamlMethod.invoke(tempInstance, is);
                    
                    if (yamlMap != null && !yamlMap.isEmpty()) {
                        propertySources.addLast(new MapPropertySource("applicationYaml", yamlMap));
                    }
                } catch (ClassNotFoundException e) {
                    // EnhancedConfigurationService 不存在，尝试使用 SnakeYAML 直接解析
                    loadYamlWithSnakeYaml(propertySources, is, fileName);
                } catch (Exception e) {
                    // 如果反射失败，尝试使用 SnakeYAML 直接解析
                    loadYamlWithSnakeYaml(propertySources, is, fileName);
                }
            }
        } catch (Exception e) {
            // ignore
        }
    }
    
    /**
     * 使用 SnakeYAML 直接解析 YAML（如果可用）
     */
    private void loadYamlWithSnakeYaml(MutablePropertySources propertySources, InputStream is, String fileName) {
        try {
            // 使用反射加载 SnakeYAML（避免直接依赖）
            Class<?> yamlClass = Class.forName("org.yaml.snakeyaml.Yaml");
            Object yaml = yamlClass.getDeclaredConstructor().newInstance();
            java.lang.reflect.Method loadMethod = yamlClass.getMethod("load", InputStream.class);
            Object obj = loadMethod.invoke(yaml, is);
            
            if (obj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) obj;
                // 展平嵌套的 Map
                Map<String, Object> flattened = flattenMap(map, "");
                if (!flattened.isEmpty()) {
                    propertySources.addLast(new MapPropertySource("applicationYaml", flattened));
                }
            }
        } catch (ClassNotFoundException e) {
            // SnakeYAML 不可用，忽略
        } catch (Exception e) {
            // ignore
        }
    }
    
    /**
     * 展平嵌套的 Map
     */
    private Map<String, Object> flattenMap(Map<String, Object> map, String prefix) {
        Map<String, Object> result = new java.util.HashMap<>();
        
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            
            if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                result.putAll(flattenMap(nestedMap, fullKey));
            } else if (value instanceof java.util.List) {
                // 列表转换为逗号分隔的字符串
                @SuppressWarnings("unchecked")
                java.util.List<Object> list = (java.util.List<Object>) value;
                result.put(fullKey, String.join(",", list.stream()
                    .map(Object::toString)
                    .toArray(String[]::new)));
            } else {
                result.put(fullKey, value);
            }
        }
        
        return result;
    }
    
    /**
     * 加载 Properties 配置文件
     */
    private void loadPropertiesConfiguration(MutablePropertySources propertySources, String fileName) {
        try {
            InputStream is = getClass().getClassLoader().getResourceAsStream(fileName);
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                propertySources.addLast(new MapPropertySource(
                    fileName.replace(".properties", "Properties"), (Map) props));
            }
        } catch (IOException e) {
            // ignore
        }
    }
}

