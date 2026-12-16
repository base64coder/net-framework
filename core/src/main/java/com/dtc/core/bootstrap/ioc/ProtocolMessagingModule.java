package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.core.network.ProtocolExtensionInitializer;
import com.dtc.core.network.ProtocolExtensionRegistry;
import com.dtc.core.network.exception.GlobalExceptionHandler;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;
import com.dtc.core.network.i18n.I18nMessageHandler;
import com.dtc.core.network.response.ApiResponseConverter;
import com.dtc.core.network.response.ResponseEnvelopeSupport;
import com.dtc.framework.context.MessageSource;
import com.dtc.framework.context.support.ResourceBundleMessageSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

/**
 * 协议无关的消息信封、国际化与异常支撑绑定模块（替代原历史遗留的 {@code WebModule} 命名）。
 */
public class ProtocolMessagingModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(ProtocolMessagingModule.class);

    @Override
    protected void configure() {
        log.info("Configuring protocol messaging & envelope support module...");

        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasenames("messages");
        messageSource.setDefaultEncoding("UTF-8");
        bind(MessageSource.class).toInstance(messageSource);

        bind(ObjectMapper.class).toInstance(new ObjectMapper());

        bind(I18nMessageHandler.class).in(Singleton.class);
        bind(ApiResponseConverter.class).in(Singleton.class);

        bind(ProtocolExtensionRegistry.class).in(Singleton.class);
        bind(ProtocolExtensionInitializer.class).in(Singleton.class);

        bind(GlobalExceptionHandler.class).in(Singleton.class);
        bind(ResponseEnvelopeSupport.class).in(Singleton.class);
        bind(NetworkMessageExceptionSupport.class).in(Singleton.class);

        log.info("Protocol messaging & envelope support module configured successfully");
    }
}
