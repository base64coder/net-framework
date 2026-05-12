package com.dtc.core.bootstrap.ioc;

import com.dtc.core.network.http.CoreRoutingHttpRequestDispatching;
import com.dtc.core.validation.ValidationInterceptor;
import com.google.inject.AbstractModule;
import com.google.inject.matcher.AbstractMatcher;
import com.google.inject.matcher.Matchers;

public class ValidationModule extends AbstractModule {

    private static final AbstractMatcher<Class<?>> VALIDATION_CLASS_MATCHER = new AbstractMatcher<Class<?>>() {
        @Override
        public boolean matches(Class<?> type) {
            if (CoreRoutingHttpRequestDispatching.class.isAssignableFrom(type)) {
                return false;
            }
            String n = type.getName();
            if (n.startsWith("com.dtc.core.persistence.")) {
                return false;
            }
            // Netty 启动/绑定等非业务方法不应被校验 AOP 包装
            if (n.startsWith("com.dtc.core.network.netty.")) {
                return false;
            }
            return true;
        }
    };

    @Override
    protected void configure() {
        // Guice 方法拦截通过子类化实现；不可对 final 类型（如 CoreRoutingHttpRequestDispatching）织入
        bindInterceptor(VALIDATION_CLASS_MATCHER, Matchers.any(), new ValidationInterceptor());
    }
}
