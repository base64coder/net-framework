package com.dtc.net.http.mvc;

import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.framework.web.servlet.DispatcherServlet;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.TypeLiteral;

/**
 * 绑定 Servlet MVC 派发链（{@link DispatcherServlet} + 统一派发实现）。
 */
public final class MvcHttpDispatchModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(DispatcherServlet.class).in(Singleton.class);
        bind(new TypeLiteral<HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>>>() {})
                .to(ServletMvcUnifiedHttpRequestDispatching.class)
                .in(Singleton.class);
    }
}
