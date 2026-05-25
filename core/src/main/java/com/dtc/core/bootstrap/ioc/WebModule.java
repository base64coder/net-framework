package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.core.web.i18n.I18nMessageHandler;
import com.dtc.core.web.response.ApiResponseConverter;
import com.dtc.framework.context.support.ResourceBundleMessageSource;
import com.dtc.framework.context.MessageSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class WebModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(WebModule.class);

    @Override
    protected void configure() {
        log.info("Configuring Web module...");

        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasenames("messages");
        messageSource.setDefaultEncoding("UTF-8");
        bind(MessageSource.class).toInstance(messageSource);

        bind(ObjectMapper.class).toInstance(new ObjectMapper());

        bind(I18nMessageHandler.class).in(Singleton.class);
        bind(ApiResponseConverter.class).in(Singleton.class);

        bind(com.dtc.core.network.ProtocolExtensionRegistry.class).in(Singleton.class);
        bind(com.dtc.core.network.ProtocolExtensionInitializer.class).in(Singleton.class);

        bind(com.dtc.core.network.http.HttpRequestExtension.class).in(Singleton.class);
        bind(com.dtc.core.network.http.HttpResponseExtension.class).in(Singleton.class);

        bind(com.dtc.core.network.exception.GlobalExceptionHandler.class).in(Singleton.class);
        bind(com.dtc.core.network.response.ResponseEnvelopeSupport.class).in(Singleton.class);
        bind(com.dtc.core.network.exception.NetworkMessageExceptionSupport.class).in(Singleton.class);
        bind(com.dtc.core.network.advice.ResponseWrapperAdvice.class).in(Singleton.class);

        log.info("Web module configured successfully");
    }
}
