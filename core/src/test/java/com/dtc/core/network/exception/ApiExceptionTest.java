package com.dtc.core.network.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;

import java.util.List;

/**
 * ApiException 单元测试（重点测试 ErrorDetail 相关功能）
 */
class ApiExceptionTest {
    
    @Test
    void testApiException_WithBusinessCode() {
        // 测试使用 BusinessCode 创建异常
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND);
        
        assertEquals(BusinessCode.NOT_FOUND, ex.getBusinessCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), ex.getHttpStatus());
        assertNull(ex.getArgs());
        assertNull(ex.getErrorDetails());
    }
    
    @Test
    void testApiException_WithBusinessCodeAndCause() {
        // 测试使用 BusinessCode 和 cause 创建异常
        Throwable cause = new RuntimeException("Root cause");
        ApiException ex = new ApiException(BusinessCode.INTERNAL_ERROR, cause);
        
        assertEquals(BusinessCode.INTERNAL_ERROR, ex.getBusinessCode());
        assertEquals(cause, ex.getCause());
    }
    
    @Test
    void testApiException_WithBusinessCodeAndArgs() {
        // 测试使用 BusinessCode 和参数创建异常
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, "user123");
        
        assertEquals(BusinessCode.NOT_FOUND, ex.getBusinessCode());
        assertNotNull(ex.getArgs());
        assertEquals(1, ex.getArgs().length);
        assertEquals("user123", ex.getArgs()[0]);
    }
    
    @Test
    void testApiException_WithBusinessCodeAndHttpStatus() {
        // 测试使用 BusinessCode 和自定义 HTTP 状态码创建异常
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        
        assertEquals(BusinessCode.NOT_FOUND, ex.getBusinessCode());
        assertEquals(404, ex.getHttpStatus());
    }
    
    @Test
    void testAddError_Simple() {
        // 测试添加简单错误详情
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
        ex.addError("FIELD_REQUIRED", "name字段是必需的");
        
        List<ResponseEntity.ErrorDetail> errorDetails = ex.getErrorDetails();
        assertNotNull(errorDetails);
        assertEquals(1, errorDetails.size());
        
        ResponseEntity.ErrorDetail error = errorDetails.get(0);
        assertEquals("FIELD_REQUIRED", error.getCode());
        assertEquals("name字段是必需的", error.getMessage());
        assertNull(error.getParams());
    }
    
    @Test
    void testAddError_WithParams() {
        // 测试添加带参数的错误详情
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
        List<String> params = List.of("name", "email");
        ex.addError("FIELD_INVALID", "字段格式不正确", params);
        
        List<ResponseEntity.ErrorDetail> errorDetails = ex.getErrorDetails();
        assertNotNull(errorDetails);
        assertEquals(1, errorDetails.size());
        
        ResponseEntity.ErrorDetail error = errorDetails.get(0);
        assertEquals("FIELD_INVALID", error.getCode());
        assertEquals("字段格式不正确", error.getMessage());
        assertNotNull(error.getParams());
        assertEquals(2, error.getParams().size());
        assertEquals("name", error.getParams().get(0));
        assertEquals("email", error.getParams().get(1));
    }
    
    @Test
    void testAddError_Multiple() {
        // 测试添加多个错误详情
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
        ex.addError("FIELD_REQUIRED", "name字段是必需的");
        ex.addError("FIELD_INVALID", "email格式不正确");
        ex.addError("FIELD_TOO_LONG", "description字段过长");
        
        List<ResponseEntity.ErrorDetail> errorDetails = ex.getErrorDetails();
        assertNotNull(errorDetails);
        assertEquals(3, errorDetails.size());
        
        assertEquals("FIELD_REQUIRED", errorDetails.get(0).getCode());
        assertEquals("FIELD_INVALID", errorDetails.get(1).getCode());
        assertEquals("FIELD_TOO_LONG", errorDetails.get(2).getCode());
    }
    
    @Test
    void testAddError_Chaining() {
        // 测试链式调用
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR)
            .addError("FIELD_REQUIRED", "name字段是必需的")
            .addError("FIELD_INVALID", "email格式不正确");
        
        List<ResponseEntity.ErrorDetail> errorDetails = ex.getErrorDetails();
        assertNotNull(errorDetails);
        assertEquals(2, errorDetails.size());
    }
    
    @Test
    void testGetHttpStatus_WithCustomStatus() {
        // 测试获取自定义 HTTP 状态码
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        assertEquals(404, ex.getHttpStatus());
    }
    
    @Test
    void testGetHttpStatus_WithoutCustomStatus() {
        // 测试获取默认 HTTP 状态码（使用 BusinessCode 的 code）
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND);
        assertEquals(BusinessCode.NOT_FOUND.getCode(), ex.getHttpStatus());
    }
    
    @Test
    void testSetErrorDetails() {
        // 测试设置错误详情列表
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR);
        
        List<ResponseEntity.ErrorDetail> errorDetails = List.of(
            new ResponseEntity.ErrorDetail("ERROR_1", "错误1", null),
            new ResponseEntity.ErrorDetail("ERROR_2", "错误2", null)
        );
        
        ex.setErrorDetails(errorDetails);
        
        List<ResponseEntity.ErrorDetail> result = ex.getErrorDetails();
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("ERROR_1", result.get(0).getCode());
        assertEquals("ERROR_2", result.get(1).getCode());
    }
    
    @Test
    void testErrorDetail_Structure() {
        // 测试 ErrorDetail 结构
        ResponseEntity.ErrorDetail error = new ResponseEntity.ErrorDetail(
            "FIELD_REQUIRED",
            "name字段是必需的",
            List.of("name")
        );
        
        assertEquals("FIELD_REQUIRED", error.getCode());
        assertEquals("name字段是必需的", error.getMessage());
        assertNotNull(error.getParams());
        assertEquals(1, error.getParams().size());
        assertEquals("name", error.getParams().get(0));
    }
}
