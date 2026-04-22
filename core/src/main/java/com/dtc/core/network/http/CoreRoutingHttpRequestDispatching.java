package com.dtc.core.network.http;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 仅将 HTTP 派发到 {@link HttpRequestHandler}（内核路由），不依赖 Servlet MVC。
 */
@Singleton
public final class CoreRoutingHttpRequestDispatching
        implements HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>> {

    private final HttpRequestHandler delegate;

    @Inject
    public CoreRoutingHttpRequestDispatching(@NotNull HttpRequestHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public @NotNull ResponseEntity<String> dispatch(@NotNull RequestEntity<String> request) {
        return delegate.handleRequest(request);
    }
}
