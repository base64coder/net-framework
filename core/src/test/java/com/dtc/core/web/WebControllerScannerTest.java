package com.dtc.core.web;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import org.mockito.Mock;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.annotations.web.GetMapping;
import com.dtc.annotations.web.RestController;
import com.dtc.core.network.http.HttpRouteManager;
import com.dtc.core.web.argument.HandlerMethodArgumentResolverComposite;
import com.dtc.core.web.exception.ExceptionHandlerResolver;
import com.dtc.core.web.validation.ValidationInterceptor;

/**
 * Web控制器扫描器测试
 */
// @ExtendWith(MockitoExtension.class) // 暂时注释掉，因为缺少 MockitoExtension 依赖
@DisplayName("Web控制器扫描器测试")
public class WebControllerScannerTest {

    @Mock
    private HttpRouteManager mockRouteManager;

    @Mock
    private BeanProvider mockBeanProvider;

    @Mock
    private HandlerMethodArgumentResolverComposite mockArgumentResolver;

    private WebControllerScanner scanner;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this); // 初始化 Mock 对象
        ExceptionHandlerResolver exceptionHandlerResolver = new ExceptionHandlerResolver(mockBeanProvider);
        ValidationInterceptor validationInterceptor = new ValidationInterceptor();
        scanner = new WebControllerScanner(
            mockRouteManager, 
            mockBeanProvider, 
            mockArgumentResolver,
            exceptionHandlerResolver,
            validationInterceptor
        );
    }

    @Test
    @DisplayName("测试扫描并注册控制器")
    void testScanAndRegister() {
        // 准备测试Bean
        Map<String, Object> beans = new HashMap<>();
        TestController controller = new TestController();
        beans.put("testController", controller);

        when(mockBeanProvider.getAllBeans()).thenReturn(beans);

        // 执行
        scanner.scanAndRegister("com.dtc.test");

        // 验证路由管理器被调用
        verify(mockRouteManager, atLeastOnce()).registerRoute(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("测试扫描空包")
    void testScanEmptyPackage() {
        Map<String, Object> beans = new HashMap<>();
        when(mockBeanProvider.getAllBeans()).thenReturn(beans);

        // 执行，不应该抛出异常
        try {
            scanner.scanAndRegister("");
        } catch (Exception e) {
            org.junit.jupiter.api.Assertions.fail("Should not throw exception: " + e.getMessage());
        }
    }

    @Test
    @DisplayName("测试扫描非控制器Bean")
    void testScanNonControllerBeans() {
        Map<String, Object> beans = new HashMap<>();
        beans.put("regularService", new RegularService());
        when(mockBeanProvider.getAllBeans()).thenReturn(beans);

        // 执行
        scanner.scanAndRegister("com.dtc.test");

        // 验证路由管理器没有被调用（因为没有控制器）
        verify(mockRouteManager, never()).registerRoute(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("测试注册单个控制器")
    void testRegisterController() {
        TestController controller = new TestController();
        Class<?> controllerClass = TestController.class;

        // 执行（使用正确的参数顺序）
        scanner.registerController(controllerClass, controller);

        // 验证路由被注册
        verify(mockRouteManager, atLeastOnce()).registerRoute(anyString(), anyString(), any());
    }

    /**
     * 测试控制器
     */
    @RestController
    static class TestController {
        @GetMapping("/test")
        public String test() {
            return "test";
        }
    }

    /**
     * 普通服务（非控制器）
     */
    static class RegularService {
        public void doSomething() {
            // 普通服务方法
        }
    }
}
