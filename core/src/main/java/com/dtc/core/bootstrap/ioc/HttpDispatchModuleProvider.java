package com.dtc.core.bootstrap.ioc;

import java.util.Collection;
import java.util.List;

import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.CoreRoutingHttpRequestDispatching;
import com.google.inject.AbstractModule;
import com.google.inject.Module;
import com.google.inject.Singleton;
import com.google.inject.TypeLiteral;

/**
 * 默认绑定 {@link HttpRequestDispatching} 为纯路由实现；若 classpath 上存在 {@code net-http-mvc}
 * 的 Servlet 派发实现，则由该模块的 {@link ModuleProvider} 负责绑定，此处不再注册以免冲突。
 */
public final class HttpDispatchModuleProvider implements ModuleProvider {

    private static final String MVC_DISPATCH_CLASS = "com.dtc.net.http.mvc.ServletMvcUnifiedHttpRequestDispatching";

    @Override
    public Collection<? extends Module> getModules() {
        if (mvcDispatchOnClasspath()) {
            return List.of();
        }
        return List.of(new AbstractModule() {
            @Override
            protected void configure() {
                bind(new TypeLiteral<HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>>>() {})
                        .to(CoreRoutingHttpRequestDispatching.class)
                        .in(Singleton.class);
            }
        });
    }

    private static boolean mvcDispatchOnClasspath() {
        try {
            Class.forName(MVC_DISPATCH_CLASS, false, HttpDispatchModuleProvider.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
