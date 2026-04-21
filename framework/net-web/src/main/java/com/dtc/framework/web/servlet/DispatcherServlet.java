package com.dtc.framework.web.servlet;

import com.dtc.framework.web.guice.GuiceServletSupport;
import com.google.inject.Injector;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 前端控制器：仅从 Guice {@link Injector} 解析 {@link HandlerMapping} / {@link HandlerAdapter} / {@link HandlerInterceptor}。
 * <p>占位实现：策略初始化通过 {@link GuiceServletSupport} 扫描绑定；后续可改为显式模块注册或 Multibinder。</p>
 */
public class DispatcherServlet extends HttpServlet {

    private final Injector injector;
    private final List<HandlerMapping> handlerMappings = new ArrayList<>();
    private final List<HandlerAdapter> handlerAdapters = new ArrayList<>();
    private final List<HandlerInterceptor> interceptors = new ArrayList<>();

    public DispatcherServlet(Injector injector) {
        this.injector = injector;
    }

    @Override
    public void init() throws ServletException {
        initStrategies(injector);
    }

    protected void initStrategies(Injector injector) {
        handlerMappings.clear();
        handlerAdapters.clear();
        interceptors.clear();
        handlerMappings.addAll(GuiceServletSupport.instancesAssignableFrom(injector, HandlerMapping.class));
        handlerAdapters.addAll(GuiceServletSupport.instancesAssignableFrom(injector, HandlerAdapter.class));
        interceptors.addAll(GuiceServletSupport.instancesAssignableFrom(injector, HandlerInterceptor.class));
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            doDispatch(req, resp);
        } catch (Exception e) {
            throw new ServletException("Request processing failed", e);
        }
    }

    protected void doDispatch(HttpServletRequest req, HttpServletResponse resp) throws Exception {
        Object handler = getHandler(req);
        if (handler == null) {
            noHandlerFound(req, resp);
            return;
        }

        HandlerExecutionChain mappedHandler = new HandlerExecutionChain(handler);
        mappedHandler.addInterceptors(this.interceptors);

        HandlerAdapter ha = getHandlerAdapter(mappedHandler.getHandler());

        if (!mappedHandler.applyPreHandle(req, resp)) {
            return;
        }

        try {
            Object mv = ha.handle(req, resp, mappedHandler.getHandler());
            mappedHandler.applyPostHandle(req, resp, mv);
            mappedHandler.triggerAfterCompletion(req, resp, null);
        } catch (Exception ex) {
            mappedHandler.triggerAfterCompletion(req, resp, ex);
            throw ex;
        }
    }

    private Object getHandler(HttpServletRequest req) throws Exception {
        for (HandlerMapping hm : this.handlerMappings) {
            Object handler = hm.getHandler(req);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    private HandlerAdapter getHandlerAdapter(Object handler) throws ServletException {
        for (HandlerAdapter ha : this.handlerAdapters) {
            if (ha.supports(handler)) {
                return ha;
            }
        }
        throw new ServletException("No adapter for handler [" + handler + "]");
    }

    private void noHandlerFound(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
}
