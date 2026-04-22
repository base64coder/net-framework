package com.dtc.net.http.mvc;

import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.http.HttpRequestDispatching;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.http.HttpRequestHandler;
import com.dtc.framework.web.servlet.DispatcherServlet;
import com.dtc.net.servlet.bridge.RequestEntityToServletAdapter;
import com.dtc.net.servlet.bridge.ServletToHttpResponseExAdapter;
import com.dtc.net.servlet.http.InMemoryHttpServletResponse;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 先尝试 {@link DispatcherServlet}（注解 MVC），404 或异常时回落到内核 {@link HttpRequestHandler}。
 */
@Singleton
public final class ServletMvcUnifiedHttpRequestDispatching
        implements HttpRequestDispatching<RequestEntity<String>, ResponseEntity<String>> {

    private static final Logger log = LoggerFactory.getLogger(ServletMvcUnifiedHttpRequestDispatching.class);

    private final HttpRequestHandler coreHandler;
    private final DispatcherServlet servletDispatcher;
    private final AtomicBoolean servletDispatcherInitialized = new AtomicBoolean(false);

    @Inject
    public ServletMvcUnifiedHttpRequestDispatching(
            @NotNull HttpRequestHandler coreHandler,
            @NotNull DispatcherServlet servletDispatcher) {
        this.coreHandler = coreHandler;
        this.servletDispatcher = servletDispatcher;
    }

    @Override
    public @NotNull ResponseEntity<String> dispatch(@NotNull RequestEntity<String> request) {
        try {
            initializeServletDispatcherIfNeeded();

            RequestEntityToServletAdapter servletRequest = new RequestEntityToServletAdapter(request);
            HttpServletResponse servletResponse = new InMemoryHttpServletResponse();
            ServletToHttpResponseExAdapter responseAdapter = new ServletToHttpResponseExAdapter(servletResponse);

            servletDispatcher.service(servletRequest, responseAdapter);

            ResponseEntity<String> response = responseAdapter.toResponseEntity();
            if (response.getStatusCode() != 404) {
                Object method = request.getProtocolAttribute("method");
                String methodStr = method instanceof String ? (String) method : "UNKNOWN";
                log.debug("Request handled by DispatcherServlet: {} {} -> {}",
                        methodStr, request.getPath(), response.getStatusCode());
                return response;
            }

            Object method = request.getProtocolAttribute("method");
            String methodStr = method instanceof String ? (String) method : "UNKNOWN";
            log.debug("DispatcherServlet returned 404, trying route manager: {} {}",
                    methodStr, request.getPath());

        } catch (Exception e) {
            log.warn("Error processing request with DispatcherServlet, falling back to route manager: {}",
                    e.getMessage());
        }

        return coreHandler.handleRequest(request);
    }

    private void initializeServletDispatcherIfNeeded() {
        if (!servletDispatcherInitialized.get()) {
            synchronized (this) {
                if (!servletDispatcherInitialized.get()) {
                    try {
                        servletDispatcher.init();
                        servletDispatcherInitialized.set(true);
                        log.info("DispatcherServlet initialized successfully");
                    } catch (ServletException e) {
                        log.error("Failed to initialize DispatcherServlet", e);
                    }
                }
            }
        }
    }
}
