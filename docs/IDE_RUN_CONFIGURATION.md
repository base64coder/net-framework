# IDE 运行配置说明

## 问题

在多模块 Maven 项目中运行 `NetworkService` 时，如果遇到 `NoClassDefFoundError`，通常是 IDE 运行配置的类路径问题。

## 解决方案

### IntelliJ IDEA

1. **使用 Maven 运行配置（推荐）**

   - 右键点击 `core/pom.xml`
   - 选择 "Maven" -> "Run Maven Goal"
   - 输入：`exec:java -Dexec.mainClass=com.dtc.core.NetworkService`
   - 或者使用 Maven 工具栏运行 `exec:java`

2. **配置 Application 运行配置**

   - Run -> Edit Configurations
   - 添加新的 Application 配置
   - Main class: `com.dtc.core.NetworkService`
   - **重要**：在 "Use classpath of module" 中选择 `core`
   - 在 "Before launch" 中添加：
     - Maven Goal: `clean compile` (scope: `core` module)
   - 或者在 VM options 中添加：
     ```
     -Dfile.encoding=UTF-8
     ```

3. **使用 Maven 打包后运行（最可靠）**
   ```bash
   mvn clean package -DskipTests
   java -jar core/target/core-1.0-SNAPSHOT.jar
   ```

### Eclipse

1. **使用 Maven 运行**

   - 右键点击项目 -> Run As -> Maven build
   - Goals: `exec:java -Dexec.mainClass=com.dtc.core.NetworkService`

2. **配置 Java Application**
   - Run -> Run Configurations
   - 创建新的 Java Application
   - Main class: `com.dtc.core.NetworkService`
   - Project: `core`
   - 在 Classpath 标签页中，确保包含所有依赖模块

### VS Code

使用 Maven 扩展运行：

- 打开命令面板 (Ctrl+Shift+P)
- 选择 "Maven: Execute Commands"
- 输入：`exec:java -Dexec.mainClass=com.dtc.core.NetworkService`

## 验证类路径

运行前确保所有模块都已编译：

```bash
mvn clean compile -pl core -am
```

检查类文件是否存在：

```bash
# Windows PowerShell
Test-Path "core/target/classes/com/dtc/core/messaging/NetworkMessageHandler.class"

# Linux/Mac
test -f core/target/classes/com/dtc/core/messaging/NetworkMessageHandler.class
```

## 常见问题

### NoClassDefFoundError: NetworkMessageHandler

**原因**：IDE 运行配置没有包含所有依赖模块的类路径。

**解决**：

1. 确保所有模块都已编译：`mvn clean compile -pl core -am`
2. 使用 Maven 运行而不是直接运行 Java 类
3. 或者使用打包后的 JAR 文件运行

### 类路径包含问题

如果使用 Application 运行配置，确保：

- 所有依赖模块（api, net-beans, net-context, net-aop 等）都在类路径中
- 所有 Maven 依赖都在类路径中
- 使用 Maven 的类路径管理而不是手动配置

## 推荐方式

**最可靠的方式是使用 Maven 打包后运行**：

```bash
# 1. 打包所有模块
mvn clean package -DskipTests

# 2. 运行打包后的 JAR
java -jar core/target/core-1.0-SNAPSHOT.jar
```

这样可以确保所有依赖都正确包含在 JAR 文件中。
