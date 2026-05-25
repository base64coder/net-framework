package com.dtc.core.bootstrap.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 增强的配置服务
 * 
 * 支持功能：
 * - YAML 配置解析
 * - Profile 支持（dev/test/prod）
 * - 配置热更新
 * - 配置加密（敏感信息）
 * - 多环境配置管理
 * 
 * 提供配置属性绑定和管理功能
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class EnhancedConfigurationService {
    
    private static final Logger log = LoggerFactory.getLogger(EnhancedConfigurationService.class);
    
    private final ServerConfiguration serverConfiguration;
    private final Map<String, String> dynamicConfiguration;
    private final Map<String, Object> yamlConfiguration;
    private final String activeProfile;
    private final List<ConfigurationChangeListener> changeListeners;
    
    // 配置加密密钥（实际应该从安全存储获取）
    private static final String ENCRYPTION_KEY = System.getProperty("app.config.encryption.key", "");
    
    public EnhancedConfigurationService(@NotNull ServerConfiguration serverConfiguration) {
        this.serverConfiguration = serverConfiguration;
        this.dynamicConfiguration = new ConcurrentHashMap<>();
        this.yamlConfiguration = new ConcurrentHashMap<>();
        this.changeListeners = new ArrayList<>();
        
        // 获取激活的 Profile
        this.activeProfile = System.getProperty("app.profile", 
                System.getenv().getOrDefault("APP_PROFILE", "dev"));
        
        log.info("Configuration service initialized for server: {}, profile: {}", 
                serverConfiguration.getServerName(), activeProfile);
        
        // 加载配置文件
        loadConfigurationFiles();
    }
    
    /**
     * 加载配置文件
     */
    private void loadConfigurationFiles() {
        // 1. 加载 application.properties
        loadPropertiesFile("application.properties");
        
        // 2. 加载 application.yml
        loadYamlFile("application.yml");
        
        // 3. 加载 profile 特定的配置
        loadPropertiesFile("application-" + activeProfile + ".properties");
        loadYamlFile("application-" + activeProfile + ".yml");
    }
    
    /**
     * 加载 Properties 文件
     */
    private void loadPropertiesFile(String fileName) {
        try {
            // 从类路径加载
            InputStream is = getClass().getClassLoader().getResourceAsStream(fileName);
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                for (String key : props.stringPropertyNames()) {
                    dynamicConfiguration.put(key, props.getProperty(key));
                }
                log.debug("Loaded properties from: {}", fileName);
            }
            
            // 从配置目录加载
            Path configPath = serverConfiguration.getConfigFolder().resolve(fileName);
            if (Files.exists(configPath)) {
                try (InputStream fis = Files.newInputStream(configPath)) {
                    Properties props = new Properties();
                    props.load(fis);
                    for (String key : props.stringPropertyNames()) {
                        dynamicConfiguration.put(key, props.getProperty(key));
                    }
                    log.debug("Loaded properties from: {}", configPath);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load properties file: {}", fileName, e);
        }
    }
    
    /**
     * 加载 YAML 文件（简化实现）
     */
    private void loadYamlFile(String fileName) {
        try {
            // 从类路径加载
            InputStream is = getClass().getClassLoader().getResourceAsStream(fileName);
            if (is != null) {
                Map<String, Object> yaml = parseYaml(is);
                yamlConfiguration.putAll(yaml);
                log.debug("Loaded YAML from: {}", fileName);
            }
            
            // 从配置目录加载
            Path configPath = serverConfiguration.getConfigFolder().resolve(fileName);
            if (Files.exists(configPath)) {
                try (InputStream fis = Files.newInputStream(configPath)) {
                    Map<String, Object> yaml = parseYaml(fis);
                    yamlConfiguration.putAll(yaml);
                    log.debug("Loaded YAML from: {}", configPath);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load YAML file: {}", fileName, e);
        }
    }
    
    /**
     * 解析 YAML（使用 SnakeYAML）
     */
    private Map<String, Object> parseYaml(InputStream is) throws IOException {
        try {
            org.yaml.snakeyaml.Yaml yaml = new org.yaml.snakeyaml.Yaml();
            Object obj = yaml.load(is);
            
            if (obj == null) {
                return new HashMap<>();
            }
            
            if (obj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) obj;
                return flattenMap(map, "");
            } else {
                log.warn("YAML root is not a map, got: {}", obj.getClass().getName());
                return new HashMap<>();
            }
        } catch (Exception e) {
            log.error("Failed to parse YAML", e);
            return new HashMap<>();
        }
    }
    
    /**
     * 展平嵌套的 Map，将嵌套的键转换为点分隔的键
     * 例如：{app: {name: "test"}} -> {"app.name": "test"}
     */
    private Map<String, Object> flattenMap(Map<String, Object> map, String prefix) {
        Map<String, Object> result = new HashMap<>();
        
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            
            if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                result.putAll(flattenMap(nestedMap, fullKey));
            } else if (value instanceof List) {
                // 列表转换为逗号分隔的字符串
                @SuppressWarnings("unchecked")
                List<Object> list = (List<Object>) value;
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
     * 获取配置值
     */
    @Nullable
    public String getConfiguration(@NotNull String key) {
        // 1. 从动态配置获取
        String value = dynamicConfiguration.get(key);
        if (value != null) {
            return decryptIfNeeded(value);
        }
        
        // 2. 从 YAML 配置获取
        Object yamlValue = yamlConfiguration.get(key);
        if (yamlValue != null) {
            return yamlValue.toString();
        }
        
        // 3. 从系统属性获取
        value = System.getProperty(key);
        if (value != null) {
            return value;
        }
        
        // 4. 从环境变量获取
        value = System.getenv(ConfigurationService.toEnvironmentVariableName(key));
        if (value != null) {
            return value;
        }
        
        return null;
    }
    
    /**
     * 获取配置值（带默认值）
     */
    @Nullable
    public String getConfiguration(@NotNull String key, @Nullable String defaultValue) {
        String value = getConfiguration(key);
        return value != null ? value : defaultValue;
    }
    
    /**
     * 设置配置值
     */
    public void setConfiguration(@NotNull String key, @NotNull String value) {
        String oldValue = dynamicConfiguration.put(key, value);
        log.debug("Configuration updated: {} = {}", key, value);
        
        // 通知监听器
        notifyConfigurationChange(key, oldValue, value);
    }
    
    /**
     * 设置配置值（加密）
     */
    public void setEncryptedConfiguration(@NotNull String key, @NotNull String value) {
        String encrypted = encrypt(value);
        setConfiguration(key, "{encrypted}" + encrypted);
    }
    
    /**
     * 获取配置值（自动解密）
     */
    @Nullable
    public String getDecryptedConfiguration(@NotNull String key) {
        String value = getConfiguration(key);
        return decryptIfNeeded(value);
    }
    
    /**
     * 配置热更新
     */
    public void reloadConfiguration() {
        log.info("Reloading configuration...");
        dynamicConfiguration.clear();
        yamlConfiguration.clear();
        loadConfigurationFiles();
        log.info("Configuration reloaded");
    }
    
    /**
     * 获取激活的 Profile
     */
    @NotNull
    public String getActiveProfile() {
        return activeProfile;
    }
    
    /**
     * 检查是否为指定 Profile
     */
    public boolean isProfileActive(@NotNull String profile) {
        return activeProfile.equalsIgnoreCase(profile);
    }
    
    /**
     * 添加配置变更监听器
     */
    public void addChangeListener(@NotNull ConfigurationChangeListener listener) {
        changeListeners.add(listener);
    }
    
    /**
     * 通知配置变更
     */
    private void notifyConfigurationChange(String key, String oldValue, String newValue) {
        for (ConfigurationChangeListener listener : changeListeners) {
            try {
                listener.onConfigurationChange(key, oldValue, newValue);
            } catch (Exception e) {
                log.error("Error in configuration change listener", e);
            }
        }
    }
    
    /**
     * 加密配置值（简化实现）
     */
    private String encrypt(String value) {
        if (ENCRYPTION_KEY.isEmpty()) {
            log.warn("Encryption key not set, skipping encryption");
            return value;
        }
        // TODO: 实现真正的加密（使用 AES 等）
        return Base64.getEncoder().encodeToString(value.getBytes());
    }
    
    /**
     * 解密配置值（如果需要）
     */
    private String decryptIfNeeded(String value) {
        if (value != null && value.startsWith("{encrypted}")) {
            String encrypted = value.substring("{encrypted}".length());
            // TODO: 实现真正的解密
            return new String(Base64.getDecoder().decode(encrypted));
        }
        return value;
    }
    
    /**
     * 配置变更监听器
     */
    public interface ConfigurationChangeListener {
        void onConfigurationChange(String key, String oldValue, String newValue);
    }
    
    @NotNull
    public ServerConfiguration getServerConfiguration() {
        return serverConfiguration;
    }
    
    @NotNull
    public Map<String, String> getAllConfiguration() {
        return Map.copyOf(dynamicConfiguration);
    }
}

