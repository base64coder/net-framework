package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.core.web.i18n.I18nMessageHandler;
import com.dtc.core.web.response.ApiResponseConverter;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.context.MessageSource;
import com.dtc.framework.context.support.ResourceBundleMessageSource;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Web 模块
 * 配置 Web 相关的依赖注入，包括国际化支持
 * 
 * @Author Jun Liu
 * @Date 2025.12.17
 */
public class WebModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(WebModule.class);

    @Override
    protected void configure() {
        log.info("Configuring Web module...");

        // 注册 MessageSource（国际化支持）
        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasenames("messages");
        messageSource.setDefaultEncoding("UTF-8");
        bind(MessageSource.class).toInstance(messageSource);

        // 注册 ObjectMapper（如果还没有注册）
        // 注意：使用 toInstance 方式，避免重复绑定
        ObjectMapper objectMapper = new ObjectMapper();
        bind(ObjectMapper.class).toInstance(objectMapper);

        // 注册 I18nMessageHandler
        bind(I18nMessageHandler.class).asEagerSingleton();

        // 注册 ApiResponseConverter
        bind(ApiResponseConverter.class).asEagerSingleton();

        // 注册协议扩展注册表
        bind(com.dtc.core.network.ProtocolExtensionRegistry.class).asEagerSingleton();

        // 注册协议扩展初始化器
        bind(com.dtc.core.network.ProtocolExtensionInitializer.class).asEagerSingleton();

        // 注册 HTTP 协议扩展
        bind(com.dtc.core.network.http.HttpRequestExtension.class).asEagerSingleton();
        bind(com.dtc.core.network.http.HttpResponseExtension.class).asEagerSingleton();

        // 注册全局异常处理器
        bind(com.dtc.core.network.exception.GlobalExceptionHandler.class).asEagerSingleton();

        // 注册响应包装 Advice
        bind(com.dtc.core.network.advice.ResponseWrapperAdvice.class).asEagerSingleton();

        log.info("Web module configured successfully");
    }
}
