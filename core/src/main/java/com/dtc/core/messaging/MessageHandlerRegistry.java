package com.dtc.core.messaging;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.CustomHandler;
import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.MqttHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.annotations.web.UdpHandler;
import com.dtc.annotations.web.WebSocketHandler;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.scan.ComponentScanner;
import com.google.inject.Injector;

import jakarta.inject.Inject;

/**
 * 消息处理器注册表
 * 扫描并注册消息处理器，支持基于注解的消息路由
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class MessageHandlerRegistry {
    
    private static final Logger log = LoggerFactory.getLogger(MessageHandlerRegistry.class);
    
    // 协议类型 -> 路由模式 -> 处理器方法列表（按优先级排序）
    private final Map<String, Map<String, List<HandlerMethod>>> handlers = new ConcurrentHashMap<>();

    /**
     * 清空已注册处理器（扩展热加载后重新扫描前调用）。
     */
    public void clear() {
        handlers.clear();
    }

    /**
     * 扫描并注册消息处理器（使用当前线程上下文 ClassLoader）。
     */
    public void scanAndRegister(@NotNull Injector injector, @NotNull String basePackage) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = MessageHandlerRegistry.class.getClassLoader();
        }
        scanAndRegister(injector, basePackage, classLoader);
    }

    /**
     * 扫描并注册消息处理器。
     *
     * @param injector Guice 注入器（解析 core 依赖）
     * @param basePackage 基础包
     * @param classLoader 扫描与加载 Handler 类的 ClassLoader（扩展 JAR 使用扩展 ClassLoader）
     */
    public void scanAndRegister(
            @NotNull Injector injector,
            @NotNull String basePackage,
            @NotNull ClassLoader classLoader) {
        log.info("Scanning message handlers in package: {} (classLoader={})",
                basePackage, classLoader.getClass().getSimpleName());

        try {
            List<Class<?>> classes = ComponentScanner.scanClasses(basePackage, classLoader);
            int registeredClasses = 0;

            for (Class<?> clazz : classes) {
                if (hasAnnotationNamed(clazz, MessageHandler.class.getName())) {
                    registerHandlerClass(injector, clazz);
                    registeredClasses++;
                }
            }

            log.info("✅ Scanned package {}: {} @MessageHandler classes, {} protocols registered",
                    basePackage, registeredClasses, handlers.size());
        } catch (Exception e) {
            log.error("Failed to scan message handlers in package: {}", basePackage, e);
        }
    }
    
    /**
     * 注册处理器类
     */
    private void registerHandlerClass(@NotNull Injector injector, @NotNull Class<?> handlerClass) {
        try {
            Object handlerInstance = createHandlerInstance(injector, handlerClass);
            if (handlerInstance == null) {
                log.warn("Failed to create instance of handler class: {}", handlerClass.getName());
                return;
            }
            
            Method[] methods = handlerClass.getDeclaredMethods();
            for (Method method : methods) {
                if (hasAnnotationNamed(method, UdpHandler.class.getName())) {
                    registerUdpHandler(handlerInstance, method);
                }
                if (hasAnnotationNamed(method, TcpHandler.class.getName())) {
                    registerTcpHandler(handlerInstance, method);
                }
                if (hasAnnotationNamed(method, WebSocketHandler.class.getName())) {
                    registerWebSocketHandler(handlerInstance, method);
                }
                if (hasAnnotationNamed(method, MqttHandler.class.getName())) {
                    registerMqttHandler(handlerInstance, method);
                }
                if (hasAnnotationNamed(method, CustomHandler.class.getName())) {
                    registerCustomHandler(handlerInstance, method);
                }
            }
            
            log.info("Registered handler class: {} ({} methods)",
                    handlerClass.getSimpleName(), methods.length);
        } catch (Exception e) {
            log.error("Failed to register handler class: {}", handlerClass.getName(), e);
        }
    }

    /**
     * 优先 Guice 容器；扩展 ClassLoader 中的 Handler 通过 @Inject 构造器 + Injector 解析参数实例化。
     */
    @Nullable
    private Object createHandlerInstance(@NotNull Injector injector, @NotNull Class<?> handlerClass) {
        try {
            return injector.getInstance(handlerClass);
        } catch (Exception guiceError) {
            log.debug("Guice cannot provide {}, using constructor injection: {}",
                    handlerClass.getName(), guiceError.getMessage());
        }

        ClassLoader appClassLoader = MessageHandlerRegistry.class.getClassLoader();
        try {
            Constructor<?> constructor = findInjectConstructor(handlerClass);
            Class<?>[] paramTypes = constructor.getParameterTypes();
            Object[] args = new Object[paramTypes.length];
            for (int i = 0; i < paramTypes.length; i++) {
                Class<?> guiceType = Class.forName(paramTypes[i].getName(), false, appClassLoader);
                args[i] = injector.getInstance(guiceType);
            }
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        } catch (Exception e) {
            log.error("Failed to instantiate handler class: {}", handlerClass.getName(), e);
            return null;
        }
    }

    private static boolean hasAnnotationNamed(@NotNull java.lang.reflect.AnnotatedElement element, @NotNull String name) {
        for (java.lang.annotation.Annotation annotation : element.getAnnotations()) {
            if (name.equals(annotation.annotationType().getName())) {
                return true;
            }
        }
        return false;
    }

    @NotNull
    private static Constructor<?> findInjectConstructor(@NotNull Class<?> handlerClass) throws NoSuchMethodException {
        for (Constructor<?> constructor : handlerClass.getDeclaredConstructors()) {
            if (hasAnnotationNamed(constructor, Inject.class.getName())) {
                return constructor;
            }
        }
        for (Constructor<?> constructor : handlerClass.getConstructors()) {
            if (constructor.getParameterCount() == 0) {
                return constructor;
            }
        }
        if (handlerClass.getDeclaredConstructors().length == 1) {
            return handlerClass.getDeclaredConstructors()[0];
        }
        throw new NoSuchMethodException("No suitable constructor for " + handlerClass.getName());
    }
    
    /**
     * 注册UDP处理器
     */
    private void registerUdpHandler(@NotNull Object handlerInstance, @NotNull Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (!UdpHandler.class.getName().equals(annotation.annotationType().getName())) {
                continue;
            }
            String route = readAnnotationString(annotation, "value", "");
            int priority = readAnnotationInt(annotation, "priority", 0);
            registerHandler("UDP", route, handlerInstance, method, priority);
            return;
        }
    }
    
    /**
     * 注册TCP处理器
     */
    private void registerTcpHandler(@NotNull Object handlerInstance, @NotNull Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (!TcpHandler.class.getName().equals(annotation.annotationType().getName())) {
                continue;
            }
            String route = readAnnotationString(annotation, "value", "");
            int priority = readAnnotationInt(annotation, "priority", 0);
            registerHandler("TCP", route, handlerInstance, method, priority);
            return;
        }
    }
    
    /**
     * 注册WebSocket处理器
     */
    private void registerWebSocketHandler(@NotNull Object handlerInstance, @NotNull Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (!WebSocketHandler.class.getName().equals(annotation.annotationType().getName())) {
                continue;
            }
            String route = readAnnotationString(annotation, "value", "");
            int priority = readAnnotationInt(annotation, "priority", 0);
            registerHandler("WebSocket", route, handlerInstance, method, priority);
            return;
        }
    }
    
    /**
     * 注册 Custom 协议处理器
     */
    private void registerCustomHandler(@NotNull Object handlerInstance, @NotNull Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (!CustomHandler.class.getName().equals(annotation.annotationType().getName())) {
                continue;
            }
            String route = readAnnotationString(annotation, "value", "");
            int priority = readAnnotationInt(annotation, "priority", 0);
            registerHandler("Custom", route, handlerInstance, method, priority);
            return;
        }
    }

    /**
     * 注册MQTT处理器
     */
    private void registerMqttHandler(@NotNull Object handlerInstance, @NotNull Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (!MqttHandler.class.getName().equals(annotation.annotationType().getName())) {
                continue;
            }
            String messageType = readAnnotationString(annotation, "messageType", "");
            String topic = readAnnotationString(annotation, "topic", "");
            int priority = readAnnotationInt(annotation, "priority", 0);
            String route = messageType.isEmpty() ? topic : messageType + ":" + topic;
            registerHandler("MQTT", route, handlerInstance, method, priority);
            return;
        }
    }

    @NotNull
    private static String readAnnotationString(
            @NotNull java.lang.annotation.Annotation annotation,
            @NotNull String member,
            @NotNull String defaultValue) {
        try {
            Object value = annotation.annotationType().getMethod(member).invoke(annotation);
            return value != null ? value.toString() : defaultValue;
        } catch (ReflectiveOperationException e) {
            return defaultValue;
        }
    }

    private static int readAnnotationInt(
            @NotNull java.lang.annotation.Annotation annotation,
            @NotNull String member,
            int defaultValue) {
        try {
            Object value = annotation.annotationType().getMethod(member).invoke(annotation);
            return value instanceof Number number ? number.intValue() : defaultValue;
        } catch (ReflectiveOperationException e) {
            return defaultValue;
        }
    }
    
    /**
     * 注册处理器
     */
    private void registerHandler(@NotNull String protocol, @NotNull String route,
                                 @NotNull Object handlerInstance, @NotNull Method method,
                                 int priority) {
        Map<String, List<HandlerMethod>> protocolHandlers = 
            handlers.computeIfAbsent(protocol, k -> new ConcurrentHashMap<>());
        
        String routeKey = route.isEmpty() ? "*" : route;
        List<HandlerMethod> handlerList = 
            protocolHandlers.computeIfAbsent(routeKey, k -> new ArrayList<>());
        
        HandlerMethod handlerMethod = new HandlerMethod(handlerInstance, method, priority);
        handlerList.add(handlerMethod);
        
        // 按优先级排序
        handlerList.sort(Comparator.comparingInt(HandlerMethod::getPriority));
        
        log.debug("Registered {} handler: {} -> {}.{}", protocol, routeKey, 
            handlerInstance.getClass().getSimpleName(), method.getName());
    }
    
    /**
     * 查找处理器
     * 
     * @param protocol 协议类型
     * @param message 消息内容
     * @return 处理器方法，如果未找到则返回null
     */
    @Nullable
    public HandlerMethod findHandler(@NotNull String protocol, @NotNull String message) {
        Map<String, List<HandlerMethod>> protocolHandlers = handlers.get(protocol);
        if (protocolHandlers == null || protocolHandlers.isEmpty()) {
            return null;
        }
        
        // 1. 精确匹配路由
        List<HandlerMethod> exactHandlers = protocolHandlers.get(message);
        if (exactHandlers != null && !exactHandlers.isEmpty()) {
            return exactHandlers.get(0);
        }
        
        // 2. 前缀匹配路由
        for (Map.Entry<String, List<HandlerMethod>> entry : protocolHandlers.entrySet()) {
            String route = entry.getKey();
            if (route.endsWith(":*")) {
                String prefix = route.substring(0, route.length() - 2);
                if (message.startsWith(prefix)) {
                    return entry.getValue().get(0);
                }
            }
        }
        
        // 3. 正则表达式匹配
        for (Map.Entry<String, List<HandlerMethod>> entry : protocolHandlers.entrySet()) {
            String route = entry.getKey();
            if (route.startsWith("^") || route.contains(".*")) {
                try {
                    Pattern pattern = Pattern.compile(route);
                    if (pattern.matcher(message).matches()) {
                        return entry.getValue().get(0);
                    }
                } catch (Exception e) {
                    log.warn("Invalid regex pattern: {}", route);
                }
            }
        }
        
        // 4. 使用默认通配符处理器
        List<HandlerMethod> defaultHandlers = protocolHandlers.get("*");
        if (defaultHandlers != null && !defaultHandlers.isEmpty()) {
            return defaultHandlers.get(0);
        }
        
        return null;
    }
    
    /**
     * 查找MQTT处理器
     */
    @Nullable
    public HandlerMethod findMqttHandler(@NotNull String messageType, @Nullable String topic) {
        Map<String, List<HandlerMethod>> protocolHandlers = handlers.get("MQTT");
        if (protocolHandlers == null || protocolHandlers.isEmpty()) {
            return null;
        }
        
        // 1. 精确匹配消息类型+主题
        if (topic != null && !topic.isEmpty()) {
            String route = messageType + ":" + topic;
            List<HandlerMethod> routeHandlers = protocolHandlers.get(route);
            if (routeHandlers != null && !routeHandlers.isEmpty()) {
                return routeHandlers.get(0);
            }
        }
        
        // 2. 仅匹配消息类型
        List<HandlerMethod> typeHandlers = protocolHandlers.get(messageType);
        if (typeHandlers != null && !typeHandlers.isEmpty()) {
            return typeHandlers.get(0);
        }
        
        // 3. 使用默认通配符处理器
        List<HandlerMethod> defaultHandlerList = protocolHandlers.get("*");
        if (defaultHandlerList != null && !defaultHandlerList.isEmpty()) {
            return defaultHandlerList.get(0);
        }
        
        return null;
    }

    /** 已注册协议数量（测试/诊断用）。 */
    public int getProtocolCount() {
        return handlers.size();
    }
    
    /**
     * 处理器方法
     */
    public static class HandlerMethod {
        private final Object handlerInstance;
        private final Method method;
        private final int priority;
        
        public HandlerMethod(@NotNull Object handlerInstance, @NotNull Method method, int priority) {
            this.handlerInstance = handlerInstance;
            this.method = method;
            this.priority = priority;
            this.method.setAccessible(true);
        }
        
        @NotNull
        public Object getHandlerInstance() {
            return handlerInstance;
        }
        
        @NotNull
        public Method getMethod() {
            return method;
        }
        
        public int getPriority() {
            return priority;
        }
        
        /**
         * 调用处理器方法
         */
        @Nullable
        public Object invoke(@NotNull Object... args) throws Exception {
            return method.invoke(handlerInstance, args);
        }
    }
}
