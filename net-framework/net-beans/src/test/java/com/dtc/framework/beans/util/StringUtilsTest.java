package com.dtc.framework.beans.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * StringUtils 测试
 */
@DisplayName("字符串工具类测试")
class StringUtilsTest {

    @Test
    @DisplayName("测试 isEmpty")
    void testIsEmpty() {
        assertTrue(StringUtils.isEmpty(null));
        assertTrue(StringUtils.isEmpty(""));
        assertFalse(StringUtils.isEmpty(" "));
        assertFalse(StringUtils.isEmpty("test"));
    }

    @Test
    @DisplayName("测试 hasText")
    void testHasText() {
        assertFalse(StringUtils.hasText(null));
        assertFalse(StringUtils.hasText(""));
        assertFalse(StringUtils.hasText("   "));
        assertTrue(StringUtils.hasText("test"));
        assertTrue(StringUtils.hasText(" test "));
    }

    @Test
    @DisplayName("测试 isBlank")
    void testIsBlank() {
        assertTrue(StringUtils.isBlank(null));
        assertTrue(StringUtils.isBlank(""));
        assertTrue(StringUtils.isBlank("   "));
        assertTrue(StringUtils.isBlank("\t\n"));
        assertFalse(StringUtils.isBlank("test"));
    }

    @Test
    @DisplayName("测试 trimWhitespace")
    void testTrimWhitespace() {
        assertNull(StringUtils.trimWhitespace(null));
        assertEquals("", StringUtils.trimWhitespace(""));
        assertEquals("test", StringUtils.trimWhitespace("test"));
        assertEquals("test", StringUtils.trimWhitespace(" test "));
        assertEquals("test", StringUtils.trimWhitespace("  test  "));
    }

    @Test
    @DisplayName("测试 trimAllWhitespace")
    void testTrimAllWhitespace() {
        assertNull(StringUtils.trimAllWhitespace(null));
        assertEquals("", StringUtils.trimAllWhitespace(""));
        assertEquals("test", StringUtils.trimAllWhitespace("test"));
        assertEquals("test", StringUtils.trimAllWhitespace(" \t\ntest\n\t "));
    }

    @Test
    @DisplayName("测试 arrayToDelimitedString")
    void testArrayToDelimitedString() {
        assertEquals("", StringUtils.arrayToDelimitedString(null, ","));
        assertEquals("", StringUtils.arrayToDelimitedString(new Object[0], ","));
        assertEquals("a", StringUtils.arrayToDelimitedString(new Object[]{"a"}, ","));
        assertEquals("a,b,c", StringUtils.arrayToDelimitedString(new Object[]{"a", "b", "c"}, ","));
        assertEquals("a|b|c", StringUtils.arrayToDelimitedString(new Object[]{"a", "b", "c"}, "|"));
    }

    @Test
    @DisplayName("测试 collectionToDelimitedString")
    void testCollectionToDelimitedString() {
        assertEquals("", StringUtils.collectionToDelimitedString(null, ","));
        assertEquals("", StringUtils.collectionToDelimitedString(Collections.emptyList(), ","));
        Collection<String> coll = Arrays.asList("a", "b", "c");
        assertEquals("a,b,c", StringUtils.collectionToDelimitedString(coll, ","));
        assertEquals("a|b|c", StringUtils.collectionToDelimitedString(coll, "|"));
    }

    @Test
    @DisplayName("测试 delimitedListToStringArray")
    void testDelimitedListToStringArray() {
        assertArrayEquals(new String[0], StringUtils.delimitedListToStringArray(null, ","));
        assertArrayEquals(new String[0], StringUtils.delimitedListToStringArray("", ","));
        assertArrayEquals(new String[]{"a"}, StringUtils.delimitedListToStringArray("a", ","));
        assertArrayEquals(new String[]{"a", "b", "c"}, StringUtils.delimitedListToStringArray("a,b,c", ","));
        assertArrayEquals(new String[]{"a", "b", "c"}, StringUtils.delimitedListToStringArray("a|b|c", "|"));
    }

    @Test
    @DisplayName("测试 startsWithIgnoreCase")
    void testStartsWithIgnoreCase() {
        assertFalse(StringUtils.startsWithIgnoreCase(null, "test"));
        assertFalse(StringUtils.startsWithIgnoreCase("test", null));
        assertTrue(StringUtils.startsWithIgnoreCase("test", "te"));
        assertTrue(StringUtils.startsWithIgnoreCase("TEST", "te"));
        assertTrue(StringUtils.startsWithIgnoreCase("Test", "TE"));
        assertFalse(StringUtils.startsWithIgnoreCase("test", "es"));
    }

    @Test
    @DisplayName("测试 endsWithIgnoreCase")
    void testEndsWithIgnoreCase() {
        assertFalse(StringUtils.endsWithIgnoreCase(null, "test"));
        assertFalse(StringUtils.endsWithIgnoreCase("test", null));
        assertTrue(StringUtils.endsWithIgnoreCase("test", "st"));
        assertTrue(StringUtils.endsWithIgnoreCase("TEST", "st"));
        assertTrue(StringUtils.endsWithIgnoreCase("Test", "ST"));
        assertFalse(StringUtils.endsWithIgnoreCase("test", "es"));
    }

    @Test
    @DisplayName("测试 replace")
    void testReplace() {
        assertNull(StringUtils.replace(null, "a", "b"));
        assertEquals("test", StringUtils.replace("test", null, "b"));
        assertEquals("test", StringUtils.replace("test", "a", null));
        assertEquals("tbct", StringUtils.replace("test", "es", "bc"));
        assertEquals("test", StringUtils.replace("test", "x", "y"));
    }

    @Test
    @DisplayName("测试 delete")
    void testDelete() {
        assertNull(StringUtils.delete(null, "a"));
        assertEquals("test", StringUtils.delete("test", null));
        assertEquals("tt", StringUtils.delete("test", "es"));
        assertEquals("test", StringUtils.delete("test", "x"));
    }

    @Test
    @DisplayName("测试 capitalize")
    void testCapitalize() {
        assertNull(StringUtils.capitalize(null));
        assertEquals("", StringUtils.capitalize(""));
        assertEquals("Test", StringUtils.capitalize("test"));
        assertEquals("Test", StringUtils.capitalize("Test"));
        assertEquals("TEST", StringUtils.capitalize("TEST"));
    }

    @Test
    @DisplayName("测试 uncapitalize")
    void testUncapitalize() {
        assertNull(StringUtils.uncapitalize(null));
        assertEquals("", StringUtils.uncapitalize(""));
        assertEquals("test", StringUtils.uncapitalize("test"));
        assertEquals("test", StringUtils.uncapitalize("Test"));
        assertEquals("tEST", StringUtils.uncapitalize("TEST"));
    }

    @Test
    @DisplayName("测试 getFilename")
    void testGetFilename() {
        assertNull(StringUtils.getFilename(null));
        assertEquals("test.txt", StringUtils.getFilename("test.txt"));
        assertEquals("test.txt", StringUtils.getFilename("/path/to/test.txt"));
        assertEquals("test.txt", StringUtils.getFilename("\\path\\to\\test.txt"));
    }

    @Test
    @DisplayName("测试 getFilenameExtension")
    void testGetFilenameExtension() {
        assertNull(StringUtils.getFilenameExtension(null));
        assertNull(StringUtils.getFilenameExtension("test"));
        assertEquals("txt", StringUtils.getFilenameExtension("test.txt"));
        assertEquals("txt", StringUtils.getFilenameExtension("/path/to/test.txt"));
    }

    @Test
    @DisplayName("测试 stripFilenameExtension")
    void testStripFilenameExtension() {
        assertNull(StringUtils.stripFilenameExtension(null));
        assertEquals("test", StringUtils.stripFilenameExtension("test"));
        assertEquals("test", StringUtils.stripFilenameExtension("test.txt"));
        assertEquals("/path/to/test", StringUtils.stripFilenameExtension("/path/to/test.txt"));
    }
}

