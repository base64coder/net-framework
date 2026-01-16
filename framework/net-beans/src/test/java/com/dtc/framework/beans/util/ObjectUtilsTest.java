package com.dtc.framework.beans.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ObjectUtils 测试
 */
@DisplayName("对象工具类测试")
class ObjectUtilsTest {

    @Test
    @DisplayName("测试 isNull")
    void testIsNull() {
        assertTrue(ObjectUtils.isNull(null));
        assertFalse(ObjectUtils.isNull("test"));
        assertFalse(ObjectUtils.isNull(123));
    }

    @Test
    @DisplayName("测试 isNotNull")
    void testIsNotNull() {
        assertFalse(ObjectUtils.isNotNull(null));
        assertTrue(ObjectUtils.isNotNull("test"));
        assertTrue(ObjectUtils.isNotNull(123));
    }

    @Test
    @DisplayName("测试 containsNull")
    void testContainsNull() {
        assertTrue(ObjectUtils.containsNull((Object[]) null));
        assertTrue(ObjectUtils.containsNull("a", null, "b"));
        assertFalse(ObjectUtils.containsNull("a", "b", "c"));
    }

    @Test
    @DisplayName("测试 nullSafeHashCode")
    void testNullSafeHashCode() {
        assertEquals(0, ObjectUtils.nullSafeHashCode(null));
        assertEquals("test".hashCode(), ObjectUtils.nullSafeHashCode("test"));
        assertEquals(123, ObjectUtils.nullSafeHashCode(123));
    }

    @Test
    @DisplayName("测试 nullSafeHashCode - Array")
    void testNullSafeHashCodeArray() {
        assertEquals(0, ObjectUtils.nullSafeHashCode((Object[]) null));
        assertNotEquals(0, ObjectUtils.nullSafeHashCode(new Object[]{"a", "b"}));
        assertNotEquals(0, ObjectUtils.nullSafeHashCode(new int[]{1, 2, 3}));
    }

    @Test
    @DisplayName("测试 nullSafeEquals")
    void testNullSafeEquals() {
        assertTrue(ObjectUtils.nullSafeEquals(null, null));
        assertFalse(ObjectUtils.nullSafeEquals(null, "test"));
        assertFalse(ObjectUtils.nullSafeEquals("test", null));
        assertTrue(ObjectUtils.nullSafeEquals("test", "test"));
        assertFalse(ObjectUtils.nullSafeEquals("test", "other"));
    }

    @Test
    @DisplayName("测试 nullSafeEquals - Array")
    void testNullSafeEqualsArray() {
        assertTrue(ObjectUtils.nullSafeEquals(new int[]{1, 2, 3}, new int[]{1, 2, 3}));
        assertFalse(ObjectUtils.nullSafeEquals(new int[]{1, 2, 3}, new int[]{1, 2, 4}));
        assertTrue(ObjectUtils.nullSafeEquals(new String[]{"a", "b"}, new String[]{"a", "b"}));
    }

    @Test
    @DisplayName("测试 nullSafeToString")
    void testNullSafeToString() {
        assertEquals("null", ObjectUtils.nullSafeToString(null));
        assertEquals("test", ObjectUtils.nullSafeToString("test"));
        assertEquals("123", ObjectUtils.nullSafeToString(123));
    }

    @Test
    @DisplayName("测试 nullSafeToString - Array")
    void testNullSafeToStringArray() {
        assertEquals("null", ObjectUtils.nullSafeToString((Object[]) null));
        assertEquals("{}", ObjectUtils.nullSafeToString(new Object[0]));
        assertTrue(ObjectUtils.nullSafeToString(new Object[]{"a", "b"}).contains("a"));
    }

    @Test
    @DisplayName("测试 nullSafeClassName")
    void testNullSafeClassName() {
        assertEquals("null", ObjectUtils.nullSafeClassName(null));
        assertEquals("java.lang.String", ObjectUtils.nullSafeClassName("test"));
        assertEquals("java.lang.Integer", ObjectUtils.nullSafeClassName(123));
    }

    @Test
    @DisplayName("测试 nullSafeSimpleClassName")
    void testNullSafeSimpleClassName() {
        assertEquals("null", ObjectUtils.nullSafeSimpleClassName(null));
        assertEquals("String", ObjectUtils.nullSafeSimpleClassName("test"));
        assertEquals("Integer", ObjectUtils.nullSafeSimpleClassName(123));
    }

    @Test
    @DisplayName("测试 firstNonNull")
    void testFirstNonNull() {
        assertNull(ObjectUtils.firstNonNull(null, null, null));
        assertEquals("a", ObjectUtils.firstNonNull(null, "a", "b"));
        assertEquals("a", ObjectUtils.firstNonNull("a", "b", "c"));
    }

    @Test
    @DisplayName("测试 defaultIfNull")
    void testDefaultIfNull() {
        assertEquals("default", ObjectUtils.defaultIfNull(null, "default"));
        assertEquals("test", ObjectUtils.defaultIfNull("test", "default"));
    }

    @Test
    @DisplayName("测试 isArray")
    void testIsArray() {
        assertFalse(ObjectUtils.isArray(null));
        assertFalse(ObjectUtils.isArray("test"));
        assertTrue(ObjectUtils.isArray(new int[0]));
        assertTrue(ObjectUtils.isArray(new String[0]));
    }

    @Test
    @DisplayName("测试 isPrimitiveArray")
    void testIsPrimitiveArray() {
        assertFalse(ObjectUtils.isPrimitiveArray(null));
        assertFalse(ObjectUtils.isPrimitiveArray("test"));
        assertFalse(ObjectUtils.isPrimitiveArray(new String[0]));
        assertTrue(ObjectUtils.isPrimitiveArray(new int[0]));
        assertTrue(ObjectUtils.isPrimitiveArray(new boolean[0]));
    }
}

