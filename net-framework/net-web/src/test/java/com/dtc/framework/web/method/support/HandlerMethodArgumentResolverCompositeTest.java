package com.dtc.framework.web.method.support;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * HandlerMethodArgumentResolverComposite 测试
 */
class HandlerMethodArgumentResolverCompositeTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    private HandlerMethodArgumentResolverComposite composite;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        composite = new HandlerMethodArgumentResolverComposite();
    }

    @Test
    void testAddResolver() {
        HandlerMethodArgumentResolver resolver = mock(HandlerMethodArgumentResolver.class);
        
        HandlerMethodArgumentResolverComposite result = composite.addResolver(resolver);
        
        assertSame(composite, result);
        assertEquals(1, composite.getResolvers().size());
    }

    @Test
    void testAddResolvers() {
        HandlerMethodArgumentResolver resolver1 = mock(HandlerMethodArgumentResolver.class);
        HandlerMethodArgumentResolver resolver2 = mock(HandlerMethodArgumentResolver.class);
        
        composite.addResolvers(java.util.Arrays.asList(resolver1, resolver2));
        
        assertEquals(2, composite.getResolvers().size());
    }

    @Test
    void testSupportsParameter() throws Exception {
        Parameter parameter = getParameter("testMethod", String.class);
        HandlerMethodArgumentResolver resolver = mock(HandlerMethodArgumentResolver.class);
        when(resolver.supportsParameter(parameter)).thenReturn(true);
        
        composite.addResolver(resolver);
        
        assertTrue(composite.supportsParameter(parameter));
    }

    @Test
    void testResolveArgument() throws Exception {
        Parameter parameter = getParameter("testMethod", String.class);
        HandlerMethodArgumentResolver resolver = mock(HandlerMethodArgumentResolver.class);
        when(resolver.supportsParameter(parameter)).thenReturn(true);
        when(resolver.resolveArgument(parameter, request, response)).thenReturn("resolved");
        
        composite.addResolver(resolver);
        
        Object result = composite.resolveArgument(parameter, request, response);
        assertEquals("resolved", result);
        verify(resolver).resolveArgument(parameter, request, response);
    }

    @Test
    void testResolveArgumentThrowsException() throws Exception {
        Parameter parameter = getParameter("testMethod", String.class);
        
        assertThrows(IllegalArgumentException.class, () -> {
            composite.resolveArgument(parameter, request, response);
        });
    }

    @Test
    void testGetResolversReturnsUnmodifiableList() {
        HandlerMethodArgumentResolver resolver = mock(HandlerMethodArgumentResolver.class);
        composite.addResolver(resolver);
        
        assertThrows(UnsupportedOperationException.class, () -> {
            composite.getResolvers().add(mock(HandlerMethodArgumentResolver.class));
        });
    }

    @Test
    void testResolverCache() throws Exception {
        Parameter parameter = getParameter("testMethod", String.class);
        HandlerMethodArgumentResolver resolver = mock(HandlerMethodArgumentResolver.class);
        when(resolver.supportsParameter(parameter)).thenReturn(true);
        when(resolver.resolveArgument(parameter, request, response)).thenReturn("resolved");
        
        composite.addResolver(resolver);
        
        // 第一次调用应该检查所有解析器
        assertTrue(composite.supportsParameter(parameter));
        verify(resolver).supportsParameter(parameter);
        
        // 第二次调用应该使用缓存
        assertTrue(composite.supportsParameter(parameter));
        verify(resolver, times(2)).supportsParameter(parameter);
    }

    private Parameter getParameter(String methodName, Class<?>... paramTypes) throws Exception {
        Method method = TestController.class.getMethod(methodName, paramTypes);
        return method.getParameters()[0];
    }

    // 测试用的控制器类
    static class TestController {
        public void testMethod(String param) {
        }
    }
}

