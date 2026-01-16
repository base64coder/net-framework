package com.dtc.framework.beans.core.convert.converter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Converter 接口测试
 */
class ConverterTest {

    @Test
    void testConverterConvert() {
        Converter<String, Integer> converter = Integer::valueOf;
        
        Integer result = converter.convert("123");
        assertEquals(123, result);
    }

    @Test
    void testConverterAndThen() {
        Converter<String, Integer> stringToInt = Integer::valueOf;
        Converter<Integer, String> intToString = String::valueOf;
        
        Converter<String, String> composed = stringToInt.andThen(intToString);
        
        String result = composed.convert("456");
        assertEquals("456", result);
    }

    @Test
    void testConverterAndThenWithNull() {
        Converter<String, Integer> stringToInt = s -> s == null ? null : Integer.valueOf(s);
        Converter<Integer, String> intToString = i -> i == null ? null : String.valueOf(i);
        
        Converter<String, String> composed = stringToInt.andThen(intToString);
        
        String result = composed.convert(null);
        assertNull(result);
    }

    @Test
    void testConverterAndThenNullAfter() {
        Converter<String, Integer> stringToInt = Integer::valueOf;
        Converter<Integer, String> intToString = i -> null;
        
        Converter<String, String> composed = stringToInt.andThen(intToString);
        
        String result = composed.convert("123");
        assertNull(result);
    }

    @Test
    void testConverterAndThenThrowsException() {
        Converter<String, Integer> stringToInt = s -> {
            throw new IllegalArgumentException("Invalid");
        };
        Converter<Integer, String> intToString = String::valueOf;
        
        Converter<String, String> composed = stringToInt.andThen(intToString);
        
        assertThrows(IllegalArgumentException.class, () -> {
            composed.convert("invalid");
        });
    }
}

