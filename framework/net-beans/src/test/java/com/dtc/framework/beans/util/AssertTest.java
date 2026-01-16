package com.dtc.framework.beans.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Assert 测试
 */
@DisplayName("断言工具类测试")
class AssertTest {

    @Test
    @DisplayName("测试 notNull - 成功")
    void testNotNullSuccess() {
        assertDoesNotThrow(() -> Assert.notNull("test", "message"));
        assertDoesNotThrow(() -> Assert.notNull(123));
    }

    @Test
    @DisplayName("测试 notNull - 失败")
    void testNotNullFailure() {
        IllegalArgumentException e1 = assertThrows(IllegalArgumentException.class, 
            () -> Assert.notNull(null, "test message"));
        assertTrue(e1.getMessage().contains("test message"));
        
        IllegalArgumentException e2 = assertThrows(IllegalArgumentException.class, 
            () -> Assert.notNull(null));
        assertTrue(e2.getMessage().contains("not be null"));
    }

    @Test
    @DisplayName("测试 isNull")
    void testIsNull() {
        assertDoesNotThrow(() -> Assert.isNull(null, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isNull("test", "message"));
    }

    @Test
    @DisplayName("测试 hasText")
    void testHasText() {
        assertDoesNotThrow(() -> Assert.hasText("test", "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.hasText(null, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.hasText("", "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.hasText("   ", "message"));
    }

    @Test
    @DisplayName("测试 isTrue")
    void testIsTrue() {
        assertDoesNotThrow(() -> Assert.isTrue(true, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isTrue(false, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isTrue(false));
    }

    @Test
    @DisplayName("测试 isFalse")
    void testIsFalse() {
        assertDoesNotThrow(() -> Assert.isFalse(false, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isFalse(true, "message"));
    }

    @Test
    @DisplayName("测试 notEmpty - Array")
    void testNotEmptyArray() {
        assertDoesNotThrow(() -> Assert.notEmptyArray(new Object[]{"a"}, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyArray(null, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyArray(new Object[0], "message"));
    }

    @Test
    @DisplayName("测试 notEmpty - Collection")
    void testNotEmptyCollection() {
        List<String> list = Arrays.asList("a");
        assertDoesNotThrow(() -> Assert.notEmptyCollection(list, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyCollection(null, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyCollection(Collections.emptyList(), "message"));
    }

    @Test
    @DisplayName("测试 notEmpty - Map")
    void testNotEmptyMap() {
        Map<String, String> map = new HashMap<>();
        map.put("key", "value");
        assertDoesNotThrow(() -> Assert.notEmptyMap(map, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyMap(null, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.notEmptyMap(Collections.emptyMap(), "message"));
    }

    @Test
    @DisplayName("测试 isInstanceOf")
    void testIsInstanceOf() {
        assertDoesNotThrow(() -> Assert.isInstanceOf(String.class, "test", "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isInstanceOf(Integer.class, "test", "message"));
    }

    @Test
    @DisplayName("测试 isAssignable")
    void testIsAssignable() {
        assertDoesNotThrow(() -> Assert.isAssignable(Object.class, String.class, "message"));
        assertThrows(IllegalArgumentException.class, () -> Assert.isAssignable(String.class, Integer.class, "message"));
    }

    @Test
    @DisplayName("测试 state")
    void testState() {
        assertDoesNotThrow(() -> Assert.state(true, "message"));
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> Assert.state(false, "message"));
        assertTrue(e.getMessage().contains("message"));
    }
}

