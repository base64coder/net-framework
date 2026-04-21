package com.dtc.core.bootstrap.ioc;

import org.aopalliance.intercept.MethodInterceptor;

import com.dtc.core.aop.ReflectiveMethodInvocationAdapter;
import com.dtc.core.validation.ValidationInterceptor;
import com.google.inject.AbstractModule;
import com.google.inject.matcher.Matchers;

public class ValidationModule extends AbstractModule {

    @Override
    protected void configure() {
        ValidationInterceptor validationInterceptor = new ValidationInterceptor();
        Object proxy = ReflectiveMethodInvocationAdapter.createInterceptorProxy(validationInterceptor);
        if (!(proxy instanceof MethodInterceptor methodInterceptor)) {
            return;
        }
        bindInterceptor(Matchers.any(), Matchers.any(), methodInterceptor);
    }
}
