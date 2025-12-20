# 网络服务模板架构图 (Mermaid)

## 整体架构图

```mermaid
graph TB
    subgraph "客户端层"
        HTTP_Client[HTTP Client]
        WS_Client[WebSocket Client]
        MQTT_Client[MQTT Client]
        TCP_Client[TCP Client]
    end

    subgraph "网络服务层"
        subgraph "Netty 服务器"
            HTTP_Server[HTTP Server<br/>Port: 8080]
            WS_Server[WebSocket Server<br/>Port: 8080]
            MQTT_Server[MQTT Server<br/>Port: 1883]
            TCP_Server[TCP Server<br/>Port: 9999]
        end
    end

    subgraph "扩展层"
        HTTP_Ext[HTTP Extension]
        WS_Ext[WebSocket Extension]
        MQTT_Ext[MQTT Extension]
        TCP_Ext[TCP Extension]
    end

    subgraph "消息处理层"
        Disruptor[Disruptor Queue<br/>异步消息处理]
        HTTP_Handler[HTTP Handler]
        WS_Handler[WebSocket Handler]
        MQTT_Handler[MQTT Handler]
        TCP_Handler[TCP Handler]
    end

    subgraph "核心服务层"
        Ext_Manager[Extension Manager]
        Stats[Statistics Collector]
        Config[Configuration Manager]
        Status[Status Display]
    end

    subgraph "启动层"
        Main[NetworkService.main]
        Launcher[NetworkServiceLauncher]
        Bootstrap[ExtensionBootstrap]
        Guice[GuiceContainerFactory]
    end

    %% 连接关系
    HTTP_Client --> HTTP_Server
    WS_Client --> WS_Server
    MQTT_Client --> MQTT_Server
    TCP_Client --> TCP_Server

    HTTP_Server --> HTTP_Ext
    WS_Server --> WS_Ext
    MQTT_Server --> MQTT_Ext
    TCP_Server --> TCP_Ext

    HTTP_Ext --> Disruptor
    WS_Ext --> Disruptor
    MQTT_Ext --> Disruptor
    TCP_Ext --> Disruptor

    Disruptor --> HTTP_Handler
    Disruptor --> WS_Handler
    Disruptor --> MQTT_Handler
    Disruptor --> TCP_Handler

    Main --> Launcher
    Launcher --> Bootstrap
    Bootstrap --> Guice
    Guice --> Ext_Manager
    Ext_Manager --> Stats
    Ext_Manager --> Config
    Ext_Manager --> Status
```

## 启动生命周期图

```mermaid
sequenceDiagram
    participant Main as NetworkService.main
    participant Service as NetworkService
    participant Launcher as NetworkServiceLauncher
    participant Bootstrap as ExtensionBootstrap
    participant Netty as NettyBootstrap
    participant Ext as ExtensionManager
    participant Queue as NetworkMessageQueue

    Main->>Service: 创建 NetworkService 实例
    Main->>Service: 添加关闭钩子
    Main->>Service: 调用 start()
    
    Service->>Bootstrap: startExtensionSystem()
    Bootstrap->>Ext: 扫描扩展目录
    Bootstrap->>Ext: 加载扩展 JAR
    Bootstrap->>Ext: 创建 ClassLoader
    Bootstrap->>Ext: 实例化扩展
    Bootstrap->>Ext: 调用 extensionStart()
    
    Service->>Launcher: startServer()
    Launcher->>Netty: startServer()
    Netty->>Netty: 启动 Netty 服务器
    Netty->>Netty: 配置监听端口
    
    Service->>Queue: start()
    Queue->>Queue: 启动消息队列
    
    Service->>Service: 启动状态显示器
    
    Note over Main,Queue: 服务启动完成，开始处理消息
```

## 消息处理流程图

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Netty as Netty 服务器
    participant Ext as 协议扩展
    participant Queue as Disruptor 队列
    participant Handler as 消息处理器
    participant Response as 响应处理

    Client->>Netty: 发送消息
    Netty->>Ext: 路由到对应协议扩展
    Ext->>Ext: 创建 NetworkMessageEvent
    Ext->>Queue: publish(event)
    Queue->>Handler: 异步处理消息
    Handler->>Handler: 处理业务逻辑
    Handler->>Response: 生成响应
    Response->>Netty: 发送响应
    Netty->>Client: 返回响应
```

## 扩展系统架构图

```mermaid
graph TB
    subgraph "扩展系统"
        subgraph "扩展管理层"
            Ext_Manager[Extension Manager]
            Lifecycle[Extension Lifecycle Handler]
            Creation[Extension Creation Manager]
            Shutdown[Extension Shutdown Manager]
        end

        subgraph "扩展启动"
            Bootstrap[Extension Bootstrap]
            Loader[Extension Loader]
            Scanner[Extension Scanner]
        end

        subgraph "协议扩展"
            HTTP_Ext[HTTP Extension]
            WS_Ext[WebSocket Extension]
            MQTT_Ext[MQTT Extension]
            TCP_Ext[TCP Extension]
            Custom_Ext[Custom Extension]
        end

        subgraph "扩展配置"
            Ext_XML[extension.xml]
            Ext_JAR[扩展 JAR 文件]
            Ext_Class[扩展类文件]
        end
    end

    Bootstrap --> Loader
    Loader --> Scanner
    Scanner --> Ext_Manager
    Ext_Manager --> Lifecycle
    Lifecycle --> Creation
    Creation --> Shutdown

    Ext_XML --> Scanner
    Ext_JAR --> Loader
    Ext_Class --> Loader

    Ext_Manager --> HTTP_Ext
    Ext_Manager --> WS_Ext
    Ext_Manager --> MQTT_Ext
    Ext_Manager --> TCP_Ext
    Ext_Manager --> Custom_Ext
```

## 依赖注入架构图

```mermaid
graph TB
    subgraph "依赖注入系统"
        subgraph "Guice 容器"
            Guice[GuiceContainerFactory]
            Injector[Injector]
        end

        subgraph "核心模块"
            SystemModule[SystemInformationModule]
            ConfigModule[ConfigurationModule]
            NettyModule[NettyModule]
            ExtensionModule[ExtensionModule]
            MetricsModule[MetricsModule]
            SecurityModule[SecurityModule]
        end

        subgraph "服务组件"
            ServerConfig[ServerConfiguration]
            NettyBootstrap[NettyBootstrap]
            ExtensionBootstrap[ExtensionBootstrap]
            MessageQueue[NetworkMessageQueue]
            Statistics[StatisticsCollector]
        end
    end

    Guice --> Injector
    Injector --> SystemModule
    Injector --> ConfigModule
    Injector --> NettyModule
    Injector --> ExtensionModule
    Injector --> MetricsModule
    Injector --> SecurityModule

    SystemModule --> ServerConfig
    ConfigModule --> ServerConfig
    NettyModule --> NettyBootstrap
    ExtensionModule --> ExtensionBootstrap
    MetricsModule --> Statistics
    SecurityModule --> MessageQueue
```

## 消息队列架构图

```mermaid
graph TB
    subgraph "消息队列系统"
        subgraph "Disruptor 队列"
            RingBuffer[RingBuffer]
            Producer[Producer]
            Consumer[Consumer]
        end

        subgraph "消息事件"
            MessageEvent[NetworkMessageEvent]
            EventFactory[EventFactory]
        end

        subgraph "消息处理器"
            HTTP_Handler[HTTP Message Handler]
            WS_Handler[WebSocket Message Handler]
            MQTT_Handler[MQTT Message Handler]
            TCP_Handler[TCP Message Handler]
            Custom_Handler[Custom Message Handler]
        end

        subgraph "协议扩展"
            HTTP_Ext[HTTP Extension]
            WS_Ext[WebSocket Extension]
            MQTT_Ext[MQTT Extension]
            TCP_Ext[TCP Extension]
            Custom_Ext[Custom Extension]
        end
    end

    HTTP_Ext --> MessageEvent
    WS_Ext --> MessageEvent
    MQTT_Ext --> MessageEvent
    TCP_Ext --> MessageEvent
    Custom_Ext --> MessageEvent

    MessageEvent --> Producer
    Producer --> RingBuffer
    RingBuffer --> Consumer
    Consumer --> HTTP_Handler
    Consumer --> WS_Handler
    Consumer --> MQTT_Handler
    Consumer --> TCP_Handler
    Consumer --> Custom_Handler
```

## 服务配置架构图

```mermaid
graph TB
    subgraph "服务配置系统"
        subgraph "配置枚举"
            ServiceConfig[ServiceConfig 枚举]
            HTTP_Config[HTTP 服务配置]
            WS_Config[WebSocket 服务配置]
            MQTT_Config[MQTT 服务配置]
            TCP_Config[TCP 服务配置]
        end

        subgraph "配置管理"
            ConfigManager[ServiceConfigManager]
            ServerConfig[ServerConfiguration]
            ConfigBuilder[Configuration Builder]
        end

        subgraph "监听器配置"
            HTTP_Listener[HTTP 监听器<br/>Port: 8080]
            WS_Listener[WebSocket 监听器<br/>Port: 8080]
            MQTT_Listener[MQTT 监听器<br/>Port: 1883]
            TCP_Listener[TCP 监听器<br/>Port: 9999]
        end
    end

    ServiceConfig --> HTTP_Config
    ServiceConfig --> WS_Config
    ServiceConfig --> MQTT_Config
    ServiceConfig --> TCP_Config

    HTTP_Config --> ConfigManager
    WS_Config --> ConfigManager
    MQTT_Config --> ConfigManager
    TCP_Config --> ConfigManager

    ConfigManager --> ServerConfig
    ServerConfig --> ConfigBuilder
    ConfigBuilder --> HTTP_Listener
    ConfigBuilder --> WS_Listener
    ConfigBuilder --> MQTT_Listener
    ConfigBuilder --> TCP_Listener
```
