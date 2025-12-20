package com.dtc.core.extensions.model;

import java.util.HashMap;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * 扩展元数据
 * 包含扩展的基本信息和配置属性
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ExtensionMetadata {

    private final @NotNull String id;
    private final @NotNull String name;
    private final @NotNull String version;
    private final @Nullable String author;
    private final @Nullable String description;
    private final @Nullable String mainClass;
    private final int priority;
    private final int startPriority;
    private final boolean enabled;
    private final @NotNull Map<String, String> configuration;

    private ExtensionMetadata(Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.version = builder.version;
        this.author = builder.author;
        this.description = builder.description;
        this.mainClass = builder.mainClass;
        this.priority = builder.priority;
        this.startPriority = builder.startPriority;
        this.enabled = builder.enabled;
        this.configuration = builder.configuration != null ? new HashMap<>(builder.configuration) : new HashMap<>();
    }

    @NotNull
    public String getId() {
        return id;
    }

    @NotNull
    public String getName() {
        return name;
    }

    @NotNull
    public String getVersion() {
        return version;
    }

    @Nullable
    public String getAuthor() {
        return author;
    }

    @Nullable
    public String getDescription() {
        return description;
    }

    @Nullable
    public String getMainClass() {
        return mainClass;
    }

    public int getPriority() {
        return priority;
    }

    public int getStartPriority() {
        return startPriority;
    }

    public boolean isEnabled() {
        return enabled;
    }

    @NotNull
    public Map<String, String> getConfiguration() {
        return configuration;
    }

    @Nullable
    public String getConfigurationProperty(@NotNull String key) {
        return configuration.get(key);
    }

    @Nullable
    public String getConfigurationProperty(@NotNull String key, @Nullable String defaultValue) {
        return configuration.getOrDefault(key, defaultValue);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private String name;
        private String version;
        private String author;
        private String description;
        private String mainClass;
        private int priority = 100;
        private int startPriority = 1000;
        private boolean enabled = true; // ????
        private Map<String, String> configuration = new HashMap<>();

        public Builder id(@NotNull String id) {
            this.id = id;
            return this;
        }

        public Builder name(@NotNull String name) {
            this.name = name;
            return this;
        }

        public Builder version(@NotNull String version) {
            this.version = version;
            return this;
        }

        public Builder author(@Nullable String author) {
            this.author = author;
            return this;
        }

        public Builder description(@Nullable String description) {
            this.description = description;
            return this;
        }

        public Builder mainClass(@Nullable String mainClass) {
            this.mainClass = mainClass;
            return this;
        }

        public Builder priority(int priority) {
            this.priority = priority;
            return this;
        }

        public Builder startPriority(int startPriority) {
            this.startPriority = startPriority;
            return this;
        }

        public Builder enabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public Builder configuration(@NotNull Map<String, String> configuration) {
            this.configuration = configuration;
            return this;
        }

        public Builder addConfigurationProperty(@NotNull String key, @Nullable String value) {
            if (value != null) {
                this.configuration.put(key, value);
            }
            return this;
        }

        public ExtensionMetadata build() {
            if (id == null || name == null || version == null) {
                throw new IllegalArgumentException("ID, name, and version are required");
            }
            return new ExtensionMetadata(this);
        }
    }
}
