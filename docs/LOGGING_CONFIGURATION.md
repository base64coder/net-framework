# 日志配置说明

## 概述

network-service-template 框架使用 **SLF4J + Logback** 作为日志框架。本文档说明如何配置日志的存储路径和级别。

## 日志文件位置

### 默认位置

如果没有配置，日志文件默认存储在：

- **Windows**: `%TEMP%/application.log` (通常是 `C:\Users\<用户名>\AppData\Local\Temp\application.log`)
- **Linux/Mac**: `/tmp/application.log`

### 配置日志存储路径

有多种方式可以配置日志存储路径：

#### 方式 1: 使用系统属性（推荐）

在启动应用时通过 JVM 参数设置：

```bash
# 设置日志目录
java -DLOG_PATH=./logs -jar your-app.jar

# 或者设置完整的日志文件路径
java -DLOG_FILE=./logs/application.log -jar your-app.jar
```

#### 方式 2: 使用环境变量

```bash
# Windows
set LOG_PATH=./logs
java -jar your-app.jar

# Linux/Mac
export LOG_PATH=./logs
java -jar your-app.jar
```

#### 方式 3: 修改 logback-spring.xml

直接编辑 `core/src/main/resources/logback-spring.xml` 文件，修改以下配置：

```xml
<property name="LOG_PATH" value="./logs/"/>
<property name="LOG_FILE" value="${LOG_PATH}application.log"/>
```

## 日志文件说明

框架会生成以下日志文件：

1. **application.log** - 所有级别的日志（INFO、DEBUG、WARN、ERROR 等）
2. **application.log.yyyy-MM-dd.N.log.gz** - 按日期和大小滚动的历史日志（压缩格式）
3. **error.log** - 仅包含 ERROR 级别的日志
4. **error.log.yyyy-MM-dd.N.log.gz** - 错误日志的历史文件（压缩格式）

### 日志滚动策略

- **单个文件最大大小**: 10MB（可通过 `LOGBACK_ROLLINGPOLICY_MAX_FILE_SIZE` 系统属性修改）
- **保留历史文件数**: 30 天（可通过 `LOGBACK_ROLLINGPOLICY_MAX_HISTORY` 系统属性修改）
- **总大小上限**: 1GB（可通过 `LOGBACK_ROLLINGPOLICY_TOTAL_SIZE_CAP` 系统属性修改）

## 日志级别配置

### 日志级别说明

Logback 支持以下日志级别（从低到高）：

- **TRACE** - 最详细的跟踪信息
- **DEBUG** - 调试信息
- **INFO** - 一般信息（默认级别）
- **WARN** - 警告信息
- **ERROR** - 错误信息

### 配置日志级别

#### 方式 1: 使用系统属性（推荐）

```bash
# 设置根日志级别
java -Dlogging.level.root=DEBUG -jar your-app.jar

# 设置特定包的日志级别
java -Dlogging.level.com.dtc=DEBUG -Dlogging.level.io.netty=INFO -jar your-app.jar
```

#### 方式 2: 使用环境变量

```bash
# Windows
set logging.level.root=DEBUG
set logging.level.com.dtc=DEBUG

# Linux/Mac
export logging.level.root=DEBUG
export logging.level.com.dtc=DEBUG
```

#### 方式 3: 修改 logback-spring.xml

直接编辑配置文件中的 logger 配置：

```xml
<!-- 设置根日志级别 -->
<root level="DEBUG">
    ...
</root>

<!-- 设置特定包的日志级别 -->
<logger name="com.dtc" level="DEBUG"/>
<logger name="io.netty" level="INFO"/>
```

### 控制台和文件日志级别分离

框架支持为控制台和文件设置不同的日志级别：

```bash
# 控制台只显示 INFO 及以上级别
# 文件记录 DEBUG 及以上级别
java -DCONSOLE_LOG_THRESHOLD=INFO -DFILE_LOG_THRESHOLD=DEBUG -jar your-app.jar
```

## 完整配置示例

### 开发环境配置

```bash
java \
  -DLOG_PATH=./logs \
  -Dlogging.level.root=DEBUG \
  -Dlogging.level.com.dtc=DEBUG \
  -DCONSOLE_LOG_THRESHOLD=DEBUG \
  -DFILE_LOG_THRESHOLD=DEBUG \
  -jar your-app.jar
```

### 生产环境配置

```bash
java \
  -DLOG_PATH=/var/log/network-service \
  -Dlogging.level.root=INFO \
  -Dlogging.level.com.dtc=INFO \
  -DCONSOLE_LOG_THRESHOLD=WARN \
  -DFILE_LOG_THRESHOLD=INFO \
  -DLOGBACK_ROLLINGPOLICY_MAX_HISTORY=60 \
  -DLOGBACK_ROLLINGPOLICY_TOTAL_SIZE_CAP=2GB \
  -jar your-app.jar
```

## Spring Profile 支持

如果使用 Spring Profile，可以通过 `logback-spring.xml` 中的 `<springProfile>` 标签配置不同环境的日志行为：

- **dev** - 开发环境：输出到控制台和文件，级别为 DEBUG
- **prod** - 生产环境：只输出到文件，级别为 INFO，不输出到控制台

使用方式：

```bash
java -Dspring.profiles.active=prod -jar your-app.jar
```

## 常用配置参数总结

| 参数                                   | 说明                   | 默认值                       | 示例             |
| -------------------------------------- | ---------------------- | ---------------------------- | ---------------- |
| `LOG_PATH`                             | 日志文件存储目录       | 系统临时目录                 | `./logs`         |
| `LOG_FILE`                             | 日志文件完整路径       | `{LOG_PATH}/application.log` | `./logs/app.log` |
| `logging.level.root`                   | 根日志级别             | `INFO`                       | `DEBUG`          |
| `logging.level.{包名}`                 | 特定包的日志级别       | `INFO`                       | `DEBUG`          |
| `CONSOLE_LOG_THRESHOLD`                | 控制台日志级别阈值     | `INFO`                       | `DEBUG`          |
| `FILE_LOG_THRESHOLD`                   | 文件日志级别阈值       | `DEBUG`                      | `INFO`           |
| `LOGBACK_ROLLINGPOLICY_MAX_FILE_SIZE`  | 单个日志文件最大大小   | `10MB`                       | `50MB`           |
| `LOGBACK_ROLLINGPOLICY_MAX_HISTORY`    | 保留历史文件天数       | `30`                         | `60`             |
| `LOGBACK_ROLLINGPOLICY_TOTAL_SIZE_CAP` | 所有日志文件总大小上限 | `1GB`                        | `2GB`            |

## 注意事项

1. **日志文件权限**: 确保应用有权限在指定目录创建和写入日志文件
2. **磁盘空间**: 定期检查日志文件占用的磁盘空间，避免磁盘满导致应用异常
3. **性能影响**: DEBUG 级别会产生大量日志，可能影响性能，生产环境建议使用 INFO 或 WARN
4. **日志格式**: 如需自定义日志格式，可修改 `logback-spring.xml` 中的 `<pattern>` 配置

## 查看日志

### 实时查看日志

```bash
# Linux/Mac
tail -f logs/application.log

# Windows (PowerShell)
Get-Content logs/application.log -Wait -Tail 50
```

### 查看错误日志

```bash
# Linux/Mac
tail -f logs/error.log

# Windows (PowerShell)
Get-Content logs/error.log -Wait -Tail 50
```

### 搜索日志内容

```bash
# Linux/Mac - 搜索包含 "ERROR" 的行
grep "ERROR" logs/application.log

# Windows (PowerShell)
Select-String -Path logs/application.log -Pattern "ERROR"
```
