package com.dtc.framework.web.servlet.mvc.method.annotation;

import com.dtc.framework.web.bind.annotation.GetMapping;
import com.dtc.framework.web.bind.annotation.PostMapping;
import com.dtc.framework.web.bind.annotation.RequestMapping;
import com.dtc.framework.web.bind.annotation.RestController;
import com.dtc.framework.web.servlet.HandlerMapping;
import com.dtc.framework.web.util.AntPathMatcher;
import com.google.inject.Binding;
import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Singleton;
import jakarta.servlet.http.HttpServletRequest;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 基于 Guice {@link Injector} 扫描带 {@link RestController} 的绑定并注册映射（占位，替代原 ApplicationContext）。
 */
@Singleton
public class RequestMappingHandlerMapping implements HandlerMapping {

    private final Map<String, HandlerMethod> handlerMap = new HashMap<>();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final Injector injector;

    @Inject
    public RequestMappingHandlerMapping(Injector injector) {
        this.injector = injector;
        initHandlerMethods();
    }

    private void initHandlerMethods() {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Map.Entry<Key<?>, Binding<?>> entry : injector.getBindings().entrySet()) {
            Key<?> key = entry.getKey();
            Class<?> raw = key.getTypeLiteral().getRawType();
            if (raw == null || raw.isInterface()) {
                continue;
            }
            try {
                Object bean = injector.getInstance(key);
                if (bean == null || seen.contains(bean)) {
                    continue;
                }
                if (bean instanceof RequestMappingHandlerMapping) {
                    continue; // 避免构造期递归 materialize 自身
                }
                seen.add(bean);
                Class<?> beanType = bean.getClass();
                if (!beanType.isAnnotationPresent(RestController.class)) {
                    continue;
                }
                String typeMapping = "";
                if (beanType.isAnnotationPresent(RequestMapping.class)) {
                    String[] values = beanType.getAnnotation(RequestMapping.class).value();
                    if (values.length > 0) {
                        typeMapping = values[0];
                    }
                }

                for (Method method : beanType.getDeclaredMethods()) {
                    String path = null;

                    if (method.isAnnotationPresent(RequestMapping.class)) {
                        String[] values = method.getAnnotation(RequestMapping.class).value();
                        path = typeMapping + (values.length > 0 ? values[0] : "");
                    } else if (method.isAnnotationPresent(GetMapping.class)) {
                        String[] values = method.getAnnotation(GetMapping.class).value();
                        path = typeMapping + (values.length > 0 ? values[0] : "");
                    } else if (method.isAnnotationPresent(PostMapping.class)) {
                        String[] values = method.getAnnotation(PostMapping.class).value();
                        path = typeMapping + (values.length > 0 ? values[0] : "");
                    }

                    if (path != null) {
                        handlerMap.put(path, new HandlerMethod(bean, method));
                    }
                }
            } catch (RuntimeException ignored) {
                // 占位：无法实例化的绑定跳过
            }
        }
    }

    @Override
    public Object getHandler(HttpServletRequest request) throws Exception {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }

        HandlerMethod handler = handlerMap.get(uri);
        if (handler != null) {
            return handler;
        }

        for (Map.Entry<String, HandlerMethod> entry : handlerMap.entrySet()) {
            String pattern = entry.getKey();
            if (pathMatcher.match(pattern, uri)) {
                Map<String, String> variables = pathMatcher.extractUriTemplateVariables(pattern, uri);
                request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, variables);
                return entry.getValue();
            }
        }

        return null;
    }

    public static class HandlerMethod {
        private final Object bean;
        private final Method method;

        public HandlerMethod(Object bean, Method method) {
            this.bean = bean;
            this.method = method;
        }

        public Object getBean() {
            return bean;
        }

        public Method getMethod() {
            return method;
        }
    }
}
