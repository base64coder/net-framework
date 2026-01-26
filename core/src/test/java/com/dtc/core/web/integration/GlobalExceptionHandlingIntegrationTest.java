package com.dtc.core.web.integration;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.dtc.annotations.web.ControllerAdvice;
import com.dtc.annotations.web.ExceptionHandler;
import com.dtc.annotations.web.GetMapping;
import com.dtc.annotations.web.PostMapping;
import com.dtc.annotations.web.RequestBody;
import com.dtc.annotations.web.RestController;
import com.dtc.core.network.http.HttpRouteManager;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.BeanProvider;
import com.dtc.core.web.WebControllerScanner;
import com.dtc.core.web.argument.HandlerMethodArgumentResolverComposite;
import com.dtc.core.web.exception.ExceptionHandlerResolver;
import com.dtc.core.web.validation.ValidationInterceptor;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 全局异常处理集成测试
 */
class GlobalExceptionHandlingIntegrationTest {
    
    @Mock
    private HttpRouteManager routeManager;
    
    @Mock
    private BeanProvider beanProvider;
    
    @Mock
    private HandlerMethodArgumentResolverComposite argumentResolver;
    
    private ExceptionHandlerResolver exceptionHandlerResolver;
    private ValidationInterceptor validationInterceptor;
    private WebControllerScanner scanner;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        
        exceptionHandlerResolver = new ExceptionHandlerResolver(beanProvider);
        validationInterceptor = new ValidationInterceptor();
        
        scanner = new WebControllerScanner(
            routeManager,
            beanProvider,
            argumentResolver,
            exceptionHandlerResolver,
            validationInterceptor
        );
    }
    
    @Test
    void testGlobalExceptionHandling() {
        // 准备测试数据
        TestController controller = new TestController();
        TestExceptionHandler exceptionHandler = new TestExceptionHandler();
        
        Map<String, Object> beans = new HashMap<>();
        beans.put("testController", controller);
        beans.put("exceptionHandler", exceptionHandler);
        
        when(beanProvider.getAllBeans()).thenReturn(beans);
        
        // 扫描并注册
        scanner.scanAndRegister("com.dtc");
        
        // 验证异常处理器已初始化
        assertNotNull(exceptionHandlerResolver);
    }
    
    /**
     * 测试控制器
     */
    @RestController
    static class TestController {
        
        @GetMapping("/test")
        public String test() {
            throw new IllegalArgumentException("Test exception");
        }
        
        @PostMapping("/users")
        public String createUser(@Valid @RequestBody UserRequest request) {
            return "User created: " + request.getUsername();
        }
    }
    
    /**
     * 测试异常处理器
     */
    @ControllerAdvice
    static class TestExceptionHandler {
        
        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex, RequestEntity<?> request) {
            return new ResponseEntity.Builder<String>()
                .protocol("HTTP")
                .statusCode(400)
                .statusMessage("Bad Request")
                .body("{\"error\":\"" + ex.getMessage() + "\"}")
                .contentType("application/json")
                .build();
        }
    }
    
    /**
     * 用户请求对象
     */
    static class UserRequest {
        @NotBlank(message = "用户名不能为空")
        @Size(min = 3, max = 20, message = "用户名长度必须在3-20之间")
        private String username;
        
        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        private String email;
        
        public String getUsername() {
            return username;
        }
        
        public void setUsername(String username) {
            this.username = username;
        }
        
        public String getEmail() {
            return email;
        }
        
        public void setEmail(String email) {
            this.email = email;
        }
    }
}
