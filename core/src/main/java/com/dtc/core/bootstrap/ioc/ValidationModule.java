package com.dtc.core.bootstrap.ioc;

import com.dtc.core.validation.ValidationInterceptor;
import com.google.inject.AbstractModule;
import com.google.inject.matcher.AbstractMatcher;
import com.google.inject.matcher.Matchers;

public class ValidationModule extends AbstractModule {

    private static final AbstractMatcher<Class<?>> VALIDATION_CLASS_MATCHER = new AbstractMatcher<Class<?>>() {
        @Override
        public boolean matches(Class<?> type) {
            String n = type.getName();
            // Netty 启动/绑定等非业务方法不应被校验 AOP 包装
            if (n.startsWith("com.dtc.core.network.netty.")) {
                return false;
            }
            return true;
        }
    };

    @Override
    protected void configure() {
        bindInterceptor(VALIDATION_CLASS_MATCHER, Matchers.any(), new ValidationInterceptor());
    }
}
