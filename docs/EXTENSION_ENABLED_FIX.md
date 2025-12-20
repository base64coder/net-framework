# 扩展 enabled 属性修复说明

## 问题描述

在 `extension.xml` 中将 `enabled` 设置为 `false` 时，扩展仍然会被启动和运行。

## 问题原因分析

### 根本原因

框架的扩展加载机制存在以下问题：

1. **未解析配置属性**：`ExtensionLoader.parseExtensionXml()` 方法只解析了基本的元数据字段（id, name, version 等），**没有解析 `<configuration>` 标签中的属性**。

2. **只检查 DISABLED 文件**：`ExtensionLoader.loadSingleExtension()` 方法只检查是否存在 `DISABLED` 文件来判断是否禁用扩展，**没有检查 `extension.xml` 中的 `enabled` 配置属性**。

3. **元数据缺少配置存储**：`ExtensionMetadata` 类没有存储配置属性的字段，无法保存和访问 `enabled` 等配置属性。

### 代码流程

```
ExtensionLoader.loadExtensions()
  └─> ExtensionLoader.loadSingleExtension()
      └─> ExtensionLoader.readExtensionMetadata()
          └─> ExtensionLoader.parseExtensionXml()
              └─> 只解析基本字段，忽略 <configuration> 标签
      └─> 只检查 DISABLED 文件
      └─> 创建 ExtensionEvent（未考虑 enabled 属性）
```

## 修复方案

### 1. 扩展 ExtensionMetadata 类

添加了以下内容：

- `enabled` 字段：存储扩展是否启用
- `configuration` 字段：存储所有配置属性
- 相关 getter 方法

```java
private final boolean enabled;
private final @NotNull Map<String, String> configuration;

public boolean isEnabled() {
    return enabled;
}

@NotNull
public Map<String, String> getConfiguration() {
    return configuration;
}
```

### 2. 解析配置属性

在 `ExtensionLoader` 中添加了 `parseConfigurationProperties()` 方法，用于解析 `<configuration>` 标签中的所有属性：

```java
private Map<String, String> parseConfigurationProperties(@NotNull String content) {
    // 使用正则表达式匹配 <property name="xxx" value="yyy" />
    // 返回属性映射
}
```

### 3. 检查 enabled 属性

修改了 `loadSingleExtension()` 方法，在加载扩展时检查 `enabled` 属性：

```java
// 检查 enabled 配置属性（优先级高于 DISABLED 文件）
boolean enabled = metadata.isEnabled();
if (disabledByFile) {
    log.info("Extension '{}' is disabled by DISABLED file", metadata.getId());
    enabled = false;
} else if (!enabled) {
    log.info("Extension '{}' is disabled by configuration (enabled=false)", metadata.getId());
}

// 如果扩展被禁用，返回 null（不加载该扩展）
if (!enabled) {
    return null;
}
```

## 修复后的行为

### 禁用优先级

1. **DISABLED 文件**（最高优先级）：如果扩展目录中存在 `DISABLED` 文件，扩展将被禁用
2. **enabled=false**：如果 `extension.xml` 中 `enabled` 属性为 `false`，扩展将被禁用
3. **默认启用**：如果以上都不满足，扩展默认启用

### 使用示例

#### 方式 1: 使用 enabled 属性（推荐）

```xml
<?xml version="1.0" encoding="UTF-8"?>
<extension>
    <id>udp-extension</id>
    <name>UDP Protocol Extension</name>
    ...
    <configuration>
        <property name="enabled" value="false" />
        <property name="port" value="9997" />
    </configuration>
</extension>
```

#### 方式 2: 使用 DISABLED 文件

在扩展目录中创建 `DISABLED` 文件（空文件即可）：

```bash
touch extensions/udp-extension/DISABLED
```

## 测试验证

修复后，当 `enabled=false` 时：

1. ✅ 扩展不会被加载
2. ✅ 日志中会显示：`Extension 'udp-extension' is disabled by configuration (enabled=false)`
3. ✅ 扩展不会出现在已加载的扩展列表中
4. ✅ 扩展的服务不会启动

## 相关文件

- `core/src/main/java/com/dtc/core/extensions/ExtensionLoader.java` - 扩展加载器
- `core/src/main/java/com/dtc/core/extensions/model/ExtensionMetadata.java` - 扩展元数据模型

## 注意事项

1. **配置属性访问**：扩展可以通过 `ExtensionMetadata.getConfigurationProperty()` 方法访问配置属性
2. **向后兼容**：如果没有设置 `enabled` 属性，默认值为 `true`（启用）
3. **日志记录**：禁用扩展时会记录日志，便于调试和排查问题
