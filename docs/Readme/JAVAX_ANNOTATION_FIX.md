# javax.annotation.Generated 注解问题解决方案

## 问题描述

在 Java 11+ 环境中，生成的 gRPC 代码中使用了 `@javax.annotation.Generated` 注解，但该注解在较新的 Java 版本中已被移除，导致编译错误：

```java
@javax.annotation.Generated(
    value = "by gRPC proto compiler (version 1.50.2)",
    comments = "Source: tcp_service.proto")
```

## 解决方案

### 方案 1：添加 javax.annotation-api 依赖（推荐）

在 `core/pom.xml` 中添加以下依赖：

```xml
<!-- javax.annotation 支持 -->
<dependency>
    <groupId>javax.annotation</groupId>
    <artifactId>javax.annotation-api</artifactId>
    <version>1.3.2</version>
</dependency>
```

### 方案 2：使用 Jakarta EE 注解

如果方案 1 不工作，可以尝试使用 Jakarta EE 注解：

```xml
<!-- Jakarta EE 注解支持 -->
<dependency>
    <groupId>jakarta.annotation</groupId>
    <artifactId>jakarta.annotation-api</artifactId>
    <version>2.1.1</version>
</dependency>
```

### 方案 3：配置 Protobuf 编译器参数

在 `core/pom.xml` 的 Protobuf 插件配置中添加编译器参数：

```xml
<plugin>
    <groupId>org.xolstice.maven.plugins</groupId>
    <artifactId>protobuf-maven-plugin</artifactId>
    <version>0.6.1</version>
    <configuration>
        <protocArtifact>
            com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}
        </protocArtifact>
        <pluginId>grpc-java</pluginId>
        <pluginArtifact>
            io.grpc:protoc-gen-grpc-java:1.50.2:exe:${os.detected.classifier}
        </pluginArtifact>
        <!-- 添加编译器参数 -->
        <pluginParameter>--java_out=${project.build.directory}/generated-sources/protobuf/java</pluginParameter>
        <pluginParameter>--grpc-java_out=${project.build.directory}/generated-sources/protobuf/grpc-java</pluginParameter>
        <pluginParameter>--grpc-java_out=generate_equals=true:${project.build.directory}/generated-sources/protobuf/grpc-java</pluginParameter>
    </configuration>
    <executions>
        <execution>
            <goals>
                <goal>compile</goal>
                <goal>compile-custom</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

### 方案 4：手动修改生成的代码

如果上述方案都不工作，可以手动修改生成的 gRPC 代码：

1. 找到生成的文件：`core/target/generated-sources/protobuf/grpc-java/com/dtc/core/tcp/proto/TcpServiceGrpc.java`

2. 将 `@javax.annotation.Generated` 替换为：

```java
// 注释掉或删除 Generated 注解
// @javax.annotation.Generated(
//     value = "by gRPC proto compiler (version 1.50.2)",
//     comments = "Source: tcp_service.proto")
```

或者替换为：

```java
@SuppressWarnings("all")
```

### 方案 5：使用 Maven 资源过滤

在 `core/pom.xml` 中添加资源过滤配置：

```xml
<build>
    <resources>
        <resource>
            <directory>src/main/resources</directory>
            <filtering>true</filtering>
        </resource>
    </resources>
    <plugins>
        <!-- 添加资源过滤插件 -->
        <plugin>
            <groupId>com.google.code.maven-replacer-plugin</groupId>
            <artifactId>replacer</artifactId>
            <version>1.5.3</version>
            <executions>
                <execution>
                    <phase>generate-sources</phase>
                    <goals>
                        <goal>replace</goal>
                    </goals>
                </execution>
            </executions>
            <configuration>
                <includes>
                    <include>**/TcpServiceGrpc.java</include>
                </includes>
                <replacements>
                    <replacement>
                        <token>@javax.annotation.Generated</token>
                        <value>@SuppressWarnings("all")</value>
                    </replacement>
                </replacements>
            </configuration>
        </plugin>
    </plugins>
</build>
```

## 验证解决方案

### 1. 检查依赖

运行以下命令检查依赖是否正确添加：

```bash
mvn dependency:tree | grep javax.annotation
```

### 2. 重新编译

```bash
mvn clean compile -pl core
```

### 3. 检查生成的代码

查看生成的文件是否包含正确的注解：

```bash
grep -n "Generated" core/target/generated-sources/protobuf/grpc-java/com/dtc/core/tcp/proto/TcpServiceGrpc.java
```

## 最佳实践

### 1. 使用依赖管理

在父 POM 中统一管理注解依赖版本：

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>javax.annotation</groupId>
            <artifactId>javax.annotation-api</artifactId>
            <version>1.3.2</version>
        </dependency>
    </dependencies>
</dependencyManagement>
```

### 2. 配置编译器参数

在 Maven 编译插件中配置注解处理器：

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <version>3.8.1</version>
    <configuration>
        <source>11</source>
        <target>11</target>
        <annotationProcessorPaths>
            <path>
                <groupId>javax.annotation</groupId>
                <artifactId>javax.annotation-api</artifactId>
                <version>1.3.2</version>
            </path>
        </annotationProcessorPaths>
    </configuration>
</plugin>
```

### 3. 使用 IDE 配置

在 IDE 中配置注解处理器路径，确保 IDE 能正确识别注解。

## 故障排除

### 常见问题

1. **依赖冲突**
   - 检查是否有多个版本的 javax.annotation-api
   - 使用 `mvn dependency:tree` 查看依赖树

2. **编译错误**
   - 确保 Java 版本兼容
   - 检查 Maven 编译器配置

3. **IDE 问题**
   - 刷新 Maven 项目
   - 重新导入依赖
   - 清理并重新构建

### 调试技巧

```bash
# 查看详细的编译信息
mvn clean compile -X -pl core

# 检查生成的源代码
find core/target/generated-sources -name "*.java" -exec grep -l "Generated" {} \;

# 验证依赖
mvn dependency:resolve -pl core
```

## 总结

通过添加 `javax.annotation-api` 依赖，可以解决 `@javax.annotation.Generated` 注解在 Java 11+ 环境中的问题。这是最简单和最可靠的解决方案。

如果问题仍然存在，可以尝试其他方案或联系 gRPC 社区获取更多支持。
