package com.dtc.framework.beans.core.convert;

import com.dtc.framework.beans.core.convert.converter.Converter;
import com.dtc.framework.beans.core.convert.support.DefaultConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConversionService 测试
 */
class ConversionServiceTest {

    private DefaultConversionService conversionService;

    @BeforeEach
    void setUp() {
        conversionService = new DefaultConversionService();
    }

    @Test
    void testStringToInteger() {
        String source = "123";
        Integer result = conversionService.convert(source, Integer.class);
        
        assertEquals(123, result);
    }

    @Test
    void testStringToLong() {
        String source = "456789";
        Long result = conversionService.convert(source, Long.class);
        
        assertEquals(456789L, result);
    }

    @Test
    void testStringToDouble() {
        String source = "123.45";
        Double result = conversionService.convert(source, Double.class);
        
        assertEquals(123.45, result, 0.001);
    }

    @Test
    void testStringToBoolean() {
        assertTrue(conversionService.convert("true", Boolean.class));
        assertFalse(conversionService.convert("false", Boolean.class));
    }

    @Test
    void testNumberToNumber() {
        Integer intValue = 100;
        Long longValue = conversionService.convert(intValue, Long.class);
        
        assertEquals(100L, longValue);
    }

    @Test
    void testNumberToString() {
        Integer intValue = 123;
        String result = conversionService.convert(intValue, String.class);
        
        assertEquals("123", result);
    }

    @Test
    void testCanConvert() {
        assertTrue(conversionService.canConvert(String.class, Integer.class));
        assertTrue(conversionService.canConvert(Integer.class, Long.class));
        assertTrue(conversionService.canConvert(Integer.class, String.class));
        assertFalse(conversionService.canConvert(String.class, File.class));
    }

    @Test
    void testCanConvertWithTypeDescriptor() {
        TypeDescriptor sourceType = TypeDescriptor.valueOf(String.class);
        TypeDescriptor targetType = TypeDescriptor.valueOf(Integer.class);
        
        assertTrue(conversionService.canConvert(sourceType, targetType));
    }

    @Test
    void testConvertWithTypeDescriptor() {
        TypeDescriptor sourceType = TypeDescriptor.valueOf(String.class);
        TypeDescriptor targetType = TypeDescriptor.valueOf(Integer.class);
        
        Object result = conversionService.convert("123", sourceType, targetType);
        
        assertEquals(123, result);
    }

    @Test
    void testNullConversion() {
        Integer result = conversionService.convert(null, Integer.class);
        assertNull(result);
    }

    @Test
    void testCustomConverter() {
        // 注册自定义转换器
        conversionService.addConverter(String.class, CustomType.class, 
            source -> new CustomType(source));
        
        CustomType result = conversionService.convert("test", CustomType.class);
        assertNotNull(result);
        assertEquals("test", result.value);
    }

    @Test
    void testRemoveConverter() {
        conversionService.addConverter(String.class, CustomType.class, 
            source -> new CustomType(source));
        
        assertTrue(conversionService.canConvert(String.class, CustomType.class));
        
        conversionService.removeConverter(String.class, CustomType.class);
        
        // 移除后应该无法转换
        assertThrows(ConversionException.class, () -> {
            conversionService.convert("test", CustomType.class);
        });
    }

    @Test
    void testConversionException() {
        assertThrows(ConversionException.class, () -> {
            conversionService.convert("invalid", File.class);
        });
    }

    // 测试用的自定义类型
    static class CustomType {
        String value;
        
        CustomType(String value) {
            this.value = value;
        }
    }
}

