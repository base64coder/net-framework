package com.dtc.core.network.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.i18n.I18nMessageHandler;

class GlobalExceptionHandlerTest {

    @Mock
    private I18nMessageHandler i18nHandler;

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        handler = new GlobalExceptionHandler();
        injectI18nHandler(i18nHandler);
    }

    @Test
    void testHandleApiException_WithI18nHandler() {
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        RequestEntity<?> request = createRequest("HTTP", "zh-CN");

        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
                .statusCode(404)
                .businessCode(BusinessCode.NOT_FOUND.getCode())
                .message("资源未找到")
                .build();

        when(i18nHandler.processException(eq(ex), any(Locale.class))).thenReturn(processedEntity);

        ResponseEntity<Object> result = handler.handleApiException(ex, request);

        assertNotNull(result);
        assertEquals(404, result.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), result.getBusinessCode());
        assertEquals("资源未找到", result.getMessage());
        assertEquals("HTTP", result.getProtocol());
        assertEquals("application/json; charset=utf-8", result.getContentType());

        verify(i18nHandler).processException(eq(ex), any(Locale.class));
    }

    @Test
    void testHandleApiException_WithoutI18nHandler() {
        injectI18nHandler(null);

        ApiException ex = new ApiException(BusinessCode.INVALID_PARAMETER, 400);
        RequestEntity<?> request = createRequest("HTTP", "en-US");

        ResponseEntity<Object> result = handler.handleApiException(ex, request);

        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertEquals(BusinessCode.INVALID_PARAMETER.getCode(), result.getBusinessCode());
        assertEquals(BusinessCode.INVALID_PARAMETER.getMessageKey(), result.getMessage());
        assertEquals("HTTP", result.getProtocol());
        assertEquals("application/json; charset=utf-8", result.getContentType());
    }

    @Test
    void testHandle_mapsIllegalArgumentToInvalidParameter() {
        RequestEntity<?> request = createRequest("HTTP", "en-US");
        IllegalArgumentException ex = new IllegalArgumentException("bad input");

        when(i18nHandler.processException(any(ApiException.class), any(Locale.class)))
                .thenAnswer(invocation -> {
                    ApiException apiEx = invocation.getArgument(0);
                    return new ResponseEntity.Builder<Object>()
                            .statusCode(apiEx.getBusinessCode().getCode())
                            .businessCode(apiEx.getBusinessCode().getCode())
                            .message(apiEx.getBusinessCode().getMessageKey())
                            .protocol("HTTP")
                            .contentType("application/json; charset=utf-8")
                            .build();
                });

        ResponseEntity<String> result = handler.handle(request, ex);

        assertNotNull(result);
        assertEquals(BusinessCode.INVALID_PARAMETER.getCode(), result.getStatusCode());
        assertEquals(BusinessCode.INVALID_PARAMETER.getCode(), result.getBusinessCode());
    }

    @Test
    void testHandleApiException_WithErrorDetails() {
        ApiException ex = new ApiException(BusinessCode.VALIDATION_ERROR, 400);
        ex.addError("FIELD_REQUIRED", "name字段是必需的");
        ex.addError("FIELD_INVALID", "email格式不正确");

        RequestEntity<?> request = createRequest("HTTP", "zh-CN");

        List<ResponseEntity.ErrorDetail> errorDetails = new ArrayList<>();
        errorDetails.add(new ResponseEntity.ErrorDetail("FIELD_REQUIRED", "name字段是必需的", null));
        errorDetails.add(new ResponseEntity.ErrorDetail("FIELD_INVALID", "email格式不正确", null));

        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
                .statusCode(400)
                .businessCode(BusinessCode.VALIDATION_ERROR.getCode())
                .message("验证失败")
                .errors(errorDetails)
                .build();

        when(i18nHandler.processException(eq(ex), any(Locale.class))).thenReturn(processedEntity);

        ResponseEntity<Object> result = handler.handleApiException(ex, request);

        assertNotNull(result);
        assertEquals(400, result.getStatusCode());
        assertNotNull(result.getErrors());
        assertEquals(2, result.getErrors().size());
    }

    @Test
    void testHandleApiException_WithoutRequest() {
        ApiException ex = new ApiException(BusinessCode.INTERNAL_ERROR, 500);

        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
                .statusCode(500)
                .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
                .message("内部服务器错误")
                .build();

        when(i18nHandler.processException(eq(ex), any(Locale.class))).thenReturn(processedEntity);

        ResponseEntity<Object> result = handler.handleApiException(ex, null);

        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals("HTTP", result.getProtocol());
    }

    @Test
    void testHandleGeneric_WithApiException() {
        ApiException ex = new ApiException(BusinessCode.NOT_FOUND, 404);
        RequestEntity<?> request = createRequest("HTTP", "en-US");

        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
                .statusCode(404)
                .businessCode(BusinessCode.NOT_FOUND.getCode())
                .message("Not Found")
                .protocol("HTTP")
                .contentType("application/json; charset=utf-8")
                .build();

        when(i18nHandler.processException(eq(ex), any(Locale.class))).thenReturn(processedEntity);

        ResponseEntity<Object> result = handler.handleGeneric(ex, request);

        assertNotNull(result);
        assertEquals(404, result.getStatusCode());
        assertEquals(BusinessCode.NOT_FOUND.getCode(), result.getBusinessCode());
    }

    @Test
    void testHandleGeneric_WithGenericException() {
        RuntimeException ex = new RuntimeException("Test exception");
        RequestEntity<?> request = createRequest("HTTP", "en-US");

        ResponseEntity<Object> processedEntity = new ResponseEntity.Builder<Object>()
                .statusCode(500)
                .businessCode(BusinessCode.INTERNAL_ERROR.getCode())
                .message("Internal Server Error")
                .protocol("HTTP")
                .contentType("application/json; charset=utf-8")
                .build();

        when(i18nHandler.processException(any(ApiException.class), any(Locale.class)))
                .thenReturn(processedEntity);

        ResponseEntity<Object> result = handler.handleGeneric(ex, request);

        assertNotNull(result);
        assertEquals(500, result.getStatusCode());
        assertEquals(BusinessCode.INTERNAL_ERROR.getCode(), result.getBusinessCode());
    }

    private void injectI18nHandler(I18nMessageHandler i18n) {
        try {
            java.lang.reflect.Field field = GlobalExceptionHandler.class.getDeclaredField("i18nHandler");
            field.setAccessible(true);
            field.set(handler, i18n);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private RequestEntity<?> createRequest(String protocol, String acceptLanguage) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Accept-Language", acceptLanguage);

        return new RequestEntity.Builder<>()
                .protocol(protocol)
                .headers(headers)
                .build();
    }
}
