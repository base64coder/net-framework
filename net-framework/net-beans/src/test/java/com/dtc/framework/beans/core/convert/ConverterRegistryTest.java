package com.dtc.framework.beans.core.convert;

import com.dtc.framework.beans.core.convert.converter.Converter;
import com.dtc.framework.beans.core.convert.converter.ConverterRegistry;
import com.dtc.framework.beans.core.convert.support.DefaultConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConverterRegistry 测试
 */
class ConverterRegistryTest {

    private ConverterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new DefaultConversionService();
    }

    @Test
    void testAddConverter() {
        Converter<String, CustomType> converter = CustomType::new;
        registry.addConverter(String.class, CustomType.class, converter);
        
        assertTrue(((DefaultConversionService) registry).canConvert(String.class, CustomType.class));
    }

    @Test
    void testAddConverterNullSourceType() {
        assertThrows(IllegalArgumentException.class, () -> {
            registry.addConverter(null, CustomType.class, CustomType::new);
        });
    }

    @Test
    void testAddConverterNullTargetType() {
        assertThrows(IllegalArgumentException.class, () -> {
            registry.addConverter(String.class, null, CustomType::new);
        });
    }

    @Test
    void testAddConverterNullConverter() {
        assertThrows(IllegalArgumentException.class, () -> {
            registry.addConverter(String.class, CustomType.class, null);
        });
    }

    @Test
    void testRemoveConverter() {
        Converter<String, CustomType> converter = CustomType::new;
        registry.addConverter(String.class, CustomType.class, converter);
        
        assertTrue(((DefaultConversionService) registry).canConvert(String.class, CustomType.class));
        
        registry.removeConverter(String.class, CustomType.class);
        
        assertFalse(((DefaultConversionService) registry).canConvert(String.class, CustomType.class));
    }

    @Test
    void testRemoveNonExistentConverter() {
        // 移除不存在的转换器不应该抛异常
        registry.removeConverter(String.class, CustomType.class);
    }

    static class CustomType {
        String value;
        
        CustomType(String value) {
            this.value = value;
        }
    }
}

