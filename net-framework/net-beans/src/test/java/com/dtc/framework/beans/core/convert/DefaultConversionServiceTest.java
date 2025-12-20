package com.dtc.framework.beans.core.convert;

import com.dtc.framework.beans.core.convert.converter.Converter;
import com.dtc.framework.beans.core.convert.support.DefaultConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DefaultConversionService 详细测试
 */
class DefaultConversionServiceTest {

    private DefaultConversionService conversionService;

    @BeforeEach
    void setUp() {
        conversionService = new DefaultConversionService();
    }

    @Test
    void testStringToFloat() {
        String source = "123.45";
        Float result = conversionService.convert(source, Float.class);
        assertEquals(123.45f, result, 0.001f);
    }

    @Test
    void testStringToShort() {
        String source = "100";
        Short result = conversionService.convert(source, Short.class);
        assertEquals((short) 100, result);
    }

    @Test
    void testStringToByte() {
        String source = "127";
        Byte result = conversionService.convert(source, Byte.class);
        assertEquals((byte) 127, result);
    }

    @Test
    void testStringToCharacter() {
        String source = "A";
        Character result = conversionService.convert(source, Character.class);
        assertEquals('A', result);
    }

    @Test
    void testStringToCharacterInvalid() {
        String source = "AB";
        assertThrows(ConversionException.class, () -> {
            conversionService.convert(source, Character.class);
        });
    }

    @Test
    void testIntegerToShort() {
        Integer source = 100;
        Short result = conversionService.convert(source, Short.class);
        assertEquals((short) 100, result);
    }

    @Test
    void testIntegerToByte() {
        Integer source = 100;
        Byte result = conversionService.convert(source, Byte.class);
        assertEquals((byte) 100, result);
    }

    @Test
    void testDoubleToInteger() {
        Double source = 123.45;
        Integer result = conversionService.convert(source, Integer.class);
        assertEquals(123, result);
    }

    @Test
    void testLongToDouble() {
        Long source = 123L;
        Double result = conversionService.convert(source, Double.class);
        assertEquals(123.0, result, 0.001);
    }

    @Test
    void testCanConvertNullSource() {
        assertTrue(conversionService.canConvert(null, String.class));
        assertTrue(conversionService.canConvert(null, Integer.class));
    }

    @Test
    void testCanConvertNullTarget() {
        assertThrows(IllegalArgumentException.class, () -> {
            conversionService.canConvert(String.class, null);
        });
    }

    @Test
    void testCanConvertAssignable() {
        assertTrue(conversionService.canConvert(String.class, Object.class));
        assertTrue(conversionService.canConvert(Integer.class, Number.class));
    }

    @Test
    void testConvertNull() {
        String result = conversionService.convert(null, String.class);
        assertNull(result);
    }

    @Test
    void testConvertNullTarget() {
        assertThrows(IllegalArgumentException.class, () -> {
            conversionService.<String>convert("test", (Class<String>) null);
        });
    }

    @Test
    void testConvertSameType() {
        String source = "test";
        String result = conversionService.convert(source, String.class);
        assertSame(source, result);
    }

    @Test
    void testConvertWithTypeDescriptorNullSource() {
        TypeDescriptor targetType = TypeDescriptor.valueOf(String.class);
        Object result = conversionService.convert(null, targetType);
        assertNull(result);
    }

    @Test
    void testConvertWithTypeDescriptorNullSourceType() {
        TypeDescriptor targetType = TypeDescriptor.valueOf(String.class);
        Object result = conversionService.convert("test", null, targetType);
        assertEquals("test", result);
    }

    @Test
    void testConvertWithTypeDescriptorNullTarget() {
        TypeDescriptor sourceType = TypeDescriptor.valueOf(String.class);
        assertThrows(IllegalArgumentException.class, () -> {
            conversionService.convert("test", sourceType, null);
        });
    }

    @Test
    void testAddConverterUnsupportedOperation() {
        Converter<String, Integer> converter = Integer::valueOf;
        assertThrows(UnsupportedOperationException.class, () -> {
            conversionService.addConverter(converter);
        });
    }
}

