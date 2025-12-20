package com.dtc.framework.web.servlet;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * HandlerExecutionChain 测试
 */
class HandlerExecutionChainTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private Object handler;

    private HandlerExecutionChain chain;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        chain = new HandlerExecutionChain(handler);
    }

    @Test
    void testGetHandler() {
        assertSame(handler, chain.getHandler());
    }

    @Test
    void testAddInterceptor() {
        HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
        
        chain.addInterceptor(interceptor);
        
        // 验证拦截器已添加（通过 applyPreHandle）
        try {
            when(interceptor.preHandle(request, response, handler)).thenReturn(true);
            assertDoesNotThrow(() -> chain.applyPreHandle(request, response));
        } catch (Exception e) {
            fail("Unexpected exception: " + e.getMessage());
        }
    }

    @Test
    void testAddInterceptors() {
        HandlerInterceptor interceptor1 = mock(HandlerInterceptor.class);
        HandlerInterceptor interceptor2 = mock(HandlerInterceptor.class);
        
        chain.addInterceptors(java.util.Arrays.asList(interceptor1, interceptor2));
        
        try {
            when(interceptor1.preHandle(request, response, handler)).thenReturn(true);
            when(interceptor2.preHandle(request, response, handler)).thenReturn(true);
            assertDoesNotThrow(() -> chain.applyPreHandle(request, response));
        } catch (Exception e) {
            fail("Unexpected exception: " + e.getMessage());
        }
    }

    @Test
    void testApplyPreHandle() throws Exception {
        HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
        when(interceptor.preHandle(request, response, handler)).thenReturn(true);
        
        chain.addInterceptor(interceptor);
        
        boolean result = chain.applyPreHandle(request, response);
        
        assertTrue(result);
        verify(interceptor).preHandle(request, response, handler);
    }

    @Test
    void testApplyPreHandleReturnsFalse() throws Exception {
        HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
        when(interceptor.preHandle(request, response, handler)).thenReturn(false);
        
        chain.addInterceptor(interceptor);
        
        boolean result = chain.applyPreHandle(request, response);
        
        assertFalse(result);
        verify(interceptor).preHandle(request, response, handler);
    }

    @Test
    void testApplyPostHandle() {
        HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
        Object modelAndView = new Object();
        
        chain.addInterceptor(interceptor);
        try {
            chain.applyPreHandle(request, response);
            chain.applyPostHandle(request, response, modelAndView);
        } catch (Exception e) {
            fail("Unexpected exception: " + e.getMessage());
        }
        
        try {
            verify(interceptor).postHandle(request, response, handler, modelAndView);
        } catch (Exception e) {
            // ignore
        }
    }

    @Test
    void testTriggerAfterCompletion() {
        HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
        Exception ex = new Exception("test");
        
        try {
            when(interceptor.preHandle(request, response, handler)).thenReturn(true);
            chain.addInterceptor(interceptor);
            chain.applyPreHandle(request, response);
            chain.triggerAfterCompletion(request, response, ex);
        } catch (Exception e) {
            fail("Unexpected exception: " + e.getMessage());
        }
        
        try {
            verify(interceptor).afterCompletion(request, response, handler, ex);
        } catch (Exception e) {
            // ignore
        }
    }

    @Test
    void testMultipleInterceptorsOrder() throws Exception {
        HandlerInterceptor interceptor1 = mock(HandlerInterceptor.class);
        HandlerInterceptor interceptor2 = mock(HandlerInterceptor.class);
        when(interceptor1.preHandle(request, response, handler)).thenReturn(true);
        when(interceptor2.preHandle(request, response, handler)).thenReturn(true);
        
        chain.addInterceptor(interceptor1);
        chain.addInterceptor(interceptor2);
        
        chain.applyPreHandle(request, response);
        
        verify(interceptor1).preHandle(request, response, handler);
        verify(interceptor2).preHandle(request, response, handler);
    }

    @Test
    void testAfterCompletionOnlyForExecutedInterceptors() {
        HandlerInterceptor interceptor1 = mock(HandlerInterceptor.class);
        HandlerInterceptor interceptor2 = mock(HandlerInterceptor.class);
        
        try {
            when(interceptor1.preHandle(request, response, handler)).thenReturn(true);
            when(interceptor2.preHandle(request, response, handler)).thenReturn(false);
            
            chain.addInterceptor(interceptor1);
            chain.addInterceptor(interceptor2);
            
            chain.applyPreHandle(request, response);
            chain.triggerAfterCompletion(request, response, null);
        } catch (Exception e) {
            fail("Unexpected exception: " + e.getMessage());
        }
        
        // 只有 interceptor1 应该被调用 afterCompletion
        try {
            verify(interceptor1).afterCompletion(request, response, handler, null);
            verify(interceptor2, never()).afterCompletion(any(), any(), any(), any());
        } catch (Exception e) {
            // ignore
        }
    }
}

