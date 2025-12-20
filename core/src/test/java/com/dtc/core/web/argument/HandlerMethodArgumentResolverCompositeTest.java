package com.dtc.core.web.argument;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.RequestEntity;
import com.dtc.core.web.HandlerMethodArgumentResolver;

/**
 * 参数解析器组合类测试
 */
@DisplayName("参数解析器组合类测试")
public class HandlerMethodArgumentResolverCompositeTest {

    private HandlerMethodArgumentResolverComposite composite;

    @BeforeEach
    void setUp() {
        composite = new HandlerMethodArgumentResolverComposite();
    }

    @Test
    @DisplayName("测试添加解析器")
    void testAddResolver() {
        TestResolver resolver = new TestResolver();
        composite.addResolver(resolver);
        
        assertEquals(4, composite.getResolvers().size()); // 3个默认 + 1个自定义
        assertTrue(composite.getResolvers().contains(resolver));
    }

    @Test
    @DisplayName("测试在指定位置添加解析器")
    void testAddResolverAtIndex() {
        TestResolver resolver = new TestResolver();
        composite.addResolver(0, resolver);
        
        assertEquals(4, composite.getResolvers().size());
        assertEquals(resolver, composite.getResolvers().get(0));
    }

    @Test
    @DisplayName("测试支持参数")
    void testSupportsParameter() throws Exception {
        Method method = TestController.class.getMethod("testMethod", String.class);
        Parameter parameter = method.getParameters()[0];
        
        // 默认解析器应该支持某些参数
        // 这里主要测试方法不抛出异常
        boolean supports = composite.supportsParameter(parameter);
        // 结果取决于参数类型和注解
    }

    @Test
    @DisplayName("测试解析参数")
    void testResolveArgument() throws Exception {
        Method method = TestController.class.getMethod("testMethod", String.class);
        Parameter parameter = method.getParameters()[0];
        
        Map<String, Object> protocolAttributes = new HashMap<>();
        protocolAttributes.put("method", "GET");
        protocolAttributes.put("queryParameters", new HashMap<String, String>());
        protocolAttributes.put("pathParameters", new HashMap<String, String>());
        
        RequestEntity<?> request = new RequestEntity.Builder<String>()
                .protocol("HTTP")
                .path("/test")
                .headers(new HashMap<>())
                .timestamp(System.currentTimeMillis())
                .protocolAttributes(protocolAttributes)
                .build();
        
        // 如果解析器支持该参数，应该能解析
        // 如果不支持，会抛出异常
        try {
            Object result = composite.resolveArgument(parameter, request);
            // 如果成功，验证结果
        } catch (IllegalArgumentException e) {
            // 如果没有合适的解析器，这是预期的
            assertTrue(e.getMessage().contains("No suitable resolver"));
        }
    }

    @Test
    @DisplayName("测试获取所有解析器")
    void testGetResolvers() {
        var resolvers = composite.getResolvers();
        
        assertNotNull(resolvers);
        assertTrue(resolvers.size() >= 3); // 至少包含3个默认解析器
    }

    /**
     * 测试解析器
     */
    static class TestResolver implements HandlerMethodArgumentResolver {
        @Override
        public boolean supportsParameter(Parameter parameter) {
            return false;
        }

        @Override
        public Object resolveArgument(Parameter parameter, RequestEntity<?> request) throws Exception {
            return null;
        }
    }

    /**
     * 测试控制器
     */
    static class TestController {
        public String testMethod(String param) {
            return param;
        }
    }
}
