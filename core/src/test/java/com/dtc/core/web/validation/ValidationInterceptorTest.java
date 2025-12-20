package com.dtc.core.web.validation;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 验证拦截器测试
 */
class ValidationInterceptorTest {
    
    private ValidationInterceptor interceptor;
    
    @BeforeEach
    void setUp() {
        interceptor = new ValidationInterceptor();
    }
    
    @Test
    void testValidate_ValidInput() throws Exception {
        // 准备测试数据
        TestController controller = new TestController();
        Method method = TestController.class.getMethod("createUser", UserRequest.class);
        UserRequest request = new UserRequest();
        request.setUsername("testuser");
        request.setEmail("test@example.com");
        
        Object[] args = {request};
        
        // 验证应该通过
        assertDoesNotThrow(() -> interceptor.validate(method, args));
    }
    
    @Test
    void testValidate_InvalidInput() throws Exception {
        // 准备测试数据
        TestController controller = new TestController();
        Method method = TestController.class.getMethod("createUser", UserRequest.class);
        UserRequest request = new UserRequest();
        request.setUsername(""); // 无效：不能为空
        request.setEmail("invalid-email"); // 无效：不是有效的邮箱格式
        
        Object[] args = {request};
        
        // 验证应该失败
        assertThrows(ConstraintViolationException.class, () -> {
            interceptor.validate(method, args);
        });
    }
    
    /**
     * 测试控制器
     */
    static class TestController {
        public void createUser(@Valid UserRequest request) {
            // 测试方法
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
        @jakarta.validation.constraints.Email(message = "邮箱格式不正确")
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
