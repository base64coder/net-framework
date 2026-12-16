package com.dtc.core.network.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.BusinessCode;
import com.dtc.framework.context.MessageSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * I18nMessageHandler 单元测试
 */
class I18nMessageHandlerTest {
    
    @Mock
    private MessageSource messageSource;
    
    private I18nMessageHandler handler;
    
    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        handler = new I18nMessageHandler(messageSource);
    }
    
    @Test
    void testProcessException_WithLocale() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        when(messageSource.getMessage(
            BusinessCode.NOT_FOUND.getMessageKey(),
            null,
            BusinessCode.NOT_FOUND.getDefaultMessage(),
            locale))
            .thenReturn("资源未找到");
        
        // 执行测试
        ResponseEntity<String> result = handler.processException(ex, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals(404, result.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), result.getBusinessCode());
        assertEquals("资源未找到", result.getMessage());
    }
    
    @Test
    void testProcessException_WithArgs() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404, "user123");
        Locale locale = Locale.US;
        
        when(messageSource.getMessage(
            BusinessCode.NOT_FOUND.getMessageKey(),
            new Object[]{"user123"},
            BusinessCode.NOT_FOUND.getDefaultMessage(),
            locale))
            .thenReturn("User user123 not found");
        
        // 执行测试
        ResponseEntity<String> result = handler.processException(ex, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals("User user123 not found", result.getMessage());
    }
    
    @Test
    void testProcessException_WithErrorDetails() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR, 400);
        ex.addError("FIELD_REQUIRED", "name字段是必需的");
        ex.addError("FIELD_INVALID", "email格式不正确");
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        when(messageSource.getMessage(
            BusinessCode.VALIDATION_ERROR.getMessageKey(),
            null,
            BusinessCode.VALIDATION_ERROR.getDefaultMessage(),
            locale))
            .thenReturn("验证失败");
        
        when(messageSource.getMessage(
            "FIELD_REQUIRED",
            null,
            "name字段是必需的",
            locale))
            .thenReturn("name字段是必需的");
        
        when(messageSource.getMessage(
            "FIELD_INVALID",
            null,
            "email格式不正确",
            locale))
            .thenReturn("email格式不正确");
        
        // 执行测试
        ResponseEntity<String> result = handler.processException(ex, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertNotNull(result.getErrors());
        assertEquals(2, result.getErrors().size());
        assertEquals("FIELD_REQUIRED", result.getErrors().get(0).getCode());
        assertEquals("FIELD_INVALID", result.getErrors().get(1).getCode());
    }
    
    @Test
    void testProcessException_WithNullLocale() {
        // 准备测试数据
        ApiException ex = new ApiException(BusinessCode.INTERNAL_ERROR, 500);
        
        when(messageSource.getMessage(
            BusinessCode.INTERNAL_ERROR.getMessageKey(),
            null,
            BusinessCode.INTERNAL_ERROR.getDefaultMessage(),
            Locale.getDefault()))
            .thenReturn("内部服务器错误");
        
        // 执行测试
        ResponseEntity<String> result = handler.processException(ex, null);
        
        // 验证
        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals("内部服务器错误", result.getMessage());
    }
    
    @Test
    void testProcessResponseEntity_WithLocale() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .body("test data")
            .build();
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        when(messageSource.getMessage(
            "SUCCESS",
            null,
            "SUCCESS",
            locale))
            .thenReturn("操作成功");
        
        // 执行测试
        ResponseEntity<String> result = handler.processResponseEntity(responseEntity, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals(200, result.getStatusCode());
        assertEquals("操作成功", result.getMessage());
        assertEquals("test data", result.getBody());
    }
    
    @Test
    void testProcessResponseEntity_WithErrors() {
        // 准备测试数据
        List<ResponseEntity.ErrorDetail> errors = new ArrayList<>();
        errors.add(new ResponseEntity.ErrorDetail("ERROR_1", "错误1", null));
        errors.add(new ResponseEntity.ErrorDetail("ERROR_2", "错误2", null));
        
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(400)
            .businessCode(400)
            .message("VALIDATION_ERROR")
            .errors(errors)
            .build();
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        when(messageSource.getMessage("VALIDATION_ERROR", null, "VALIDATION_ERROR", locale))
            .thenReturn("验证失败");
        when(messageSource.getMessage("ERROR_1", null, "错误1", locale))
            .thenReturn("错误1");
        when(messageSource.getMessage("ERROR_2", null, "错误2", locale))
            .thenReturn("错误2");
        
        // 执行测试
        ResponseEntity<String> result = handler.processResponseEntity(responseEntity, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals("验证失败", result.getMessage());
        assertNotNull(result.getErrors());
        assertEquals(2, result.getErrors().size());
    }
    
    @Test
    void testProcessResponseEntity_WithNullLocale() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        when(messageSource.getMessage(
            "SUCCESS",
            null,
            "SUCCESS",
            Locale.getDefault()))
            .thenReturn("操作成功");
        
        // 执行测试
        ResponseEntity<String> result = handler.processResponseEntity(responseEntity, null);
        
        // 验证
        assertNotNull(result);
        assertEquals("操作成功", result.getMessage());
    }
    
    @Test
    void testProcessResponseEntity_MessageSourceThrowsException() {
        // 准备测试数据
        ResponseEntity<String> responseEntity = new ResponseEntity.Builder<String>()
            .statusCode(200)
            .businessCode(200)
            .message("SUCCESS")
            .build();
        
        Locale locale = Locale.SIMPLIFIED_CHINESE;
        
        when(messageSource.getMessage(
            "SUCCESS",
            null,
            "SUCCESS",
            locale))
            .thenThrow(new RuntimeException("MessageSource error"));
        
        // 执行测试（应该回退到默认消息）
        ResponseEntity<String> result = handler.processResponseEntity(responseEntity, locale);
        
        // 验证
        assertNotNull(result);
        assertEquals("SUCCESS", result.getMessage()); // 回退到默认消息
    }
    
    @Test
    void testParseLocale_WithValidLanguage() {
        // 测试解析有效的语言标签
        Locale locale = I18nMessageHandler.parseLocale("zh-CN");
        assertEquals(Locale.SIMPLIFIED_CHINESE.getLanguage(), locale.getLanguage());
    }
    
    @Test
    void testParseLocale_WithLanguageOnly() {
        // 测试解析只有语言的标签
        Locale locale = I18nMessageHandler.parseLocale("en");
        assertEquals(Locale.ENGLISH.getLanguage(), locale.getLanguage());
    }
    
    @Test
    void testParseLocale_WithQualityValues() {
        // 测试解析带质量值的 Accept-Language 头
        Locale locale = I18nMessageHandler.parseLocale("zh-CN,zh;q=0.9,en;q=0.8");
        assertEquals(Locale.SIMPLIFIED_CHINESE.getLanguage(), locale.getLanguage());
    }
    
    @Test
    void testParseLocale_WithNull() {
        // 测试 null 值
        Locale locale = I18nMessageHandler.parseLocale(null);
        assertEquals(Locale.getDefault(), locale);
    }
    
    @Test
    void testParseLocale_WithEmptyString() {
        // 测试空字符串
        Locale locale = I18nMessageHandler.parseLocale("");
        assertEquals(Locale.getDefault(), locale);
    }
    
    @Test
    void testParseLocale_WithWhitespace() {
        // 测试空白字符串
        Locale locale = I18nMessageHandler.parseLocale("   ");
        assertEquals(Locale.getDefault(), locale);
    }
}
