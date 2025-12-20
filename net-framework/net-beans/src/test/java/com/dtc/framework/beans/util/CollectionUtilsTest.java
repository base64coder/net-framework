package com.dtc.framework.beans.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CollectionUtils 测试
 */
@DisplayName("集合工具类测试")
class CollectionUtilsTest {

    @Test
    @DisplayName("测试 isEmpty - Collection")
    void testIsEmptyCollection() {
        assertTrue(CollectionUtils.isEmpty(null));
        assertTrue(CollectionUtils.isEmpty(Collections.emptyList()));
        assertFalse(CollectionUtils.isEmpty(Arrays.asList("a")));
    }

    @Test
    @DisplayName("测试 isNotEmpty - Collection")
    void testIsNotEmptyCollection() {
        assertFalse(CollectionUtils.isNotEmpty(null));
        assertFalse(CollectionUtils.isNotEmpty(Collections.emptyList()));
        assertTrue(CollectionUtils.isNotEmpty(Arrays.asList("a")));
    }

    @Test
    @DisplayName("测试 isEmpty - Map")
    void testIsEmptyMap() {
        assertTrue(CollectionUtils.isEmptyMap(null));
        assertTrue(CollectionUtils.isEmptyMap(Collections.emptyMap()));
        Map<String, String> map = new HashMap<>();
        map.put("key", "value");
        assertFalse(CollectionUtils.isEmptyMap(map));
    }

    @Test
    @DisplayName("测试 isEmpty - Array")
    void testIsEmptyArray() {
        assertTrue(CollectionUtils.isEmptyArray(null));
        assertTrue(CollectionUtils.isEmptyArray(new Object[0]));
        assertFalse(CollectionUtils.isEmptyArray(new Object[]{"a"}));
    }

    @Test
    @DisplayName("测试 arrayToList")
    void testArrayToList() {
        List<String> list = CollectionUtils.arrayToList(new String[]{"a", "b", "c"});
        assertEquals(3, list.size());
        assertEquals("a", list.get(0));
        assertEquals("b", list.get(1));
        assertEquals("c", list.get(2));
        
        List<String> emptyList = CollectionUtils.arrayToList(null);
        assertTrue(emptyList.isEmpty());
    }

    @Test
    @DisplayName("测试 findFirst")
    void testFindFirst() {
        List<String> list = Arrays.asList("a", "b", "c", "d");
        assertEquals("b", CollectionUtils.findFirst(list, s -> s.equals("b")));
        assertNull(CollectionUtils.findFirst(list, s -> s.equals("x")));
        assertNull(CollectionUtils.findFirst(null, s -> true));
    }

    @Test
    @DisplayName("测试 findAll")
    void testFindAll() {
        List<Integer> list = Arrays.asList(1, 2, 3, 4, 5);
        List<Integer> result = CollectionUtils.findAll(list, n -> n % 2 == 0);
        assertEquals(2, result.size());
        assertTrue(result.contains(2));
        assertTrue(result.contains(4));
        
        List<Integer> empty = CollectionUtils.findAll(null, n -> true);
        assertTrue(empty.isEmpty());
    }

    @Test
    @DisplayName("测试 contains")
    void testContains() {
        List<String> list = Arrays.asList("a", "b", "c");
        assertTrue(CollectionUtils.contains(list, "a"));
        assertFalse(CollectionUtils.contains(list, "x"));
        assertFalse(CollectionUtils.contains(null, "a"));
    }

    @Test
    @DisplayName("测试 containsAny")
    void testContainsAny() {
        List<String> source = Arrays.asList("a", "b", "c");
        List<String> candidates = Arrays.asList("b", "d");
        assertTrue(CollectionUtils.containsAny(source, candidates));
        
        List<String> noMatch = Arrays.asList("x", "y");
        assertFalse(CollectionUtils.containsAny(source, noMatch));
        assertFalse(CollectionUtils.containsAny(null, candidates));
        assertFalse(CollectionUtils.containsAny(source, null));
    }

    @Test
    @DisplayName("测试 containsAll")
    void testContainsAll() {
        List<String> source = Arrays.asList("a", "b", "c");
        List<String> candidates = Arrays.asList("a", "b");
        assertTrue(CollectionUtils.containsAll(source, candidates));
        
        List<String> notAll = Arrays.asList("a", "d");
        assertFalse(CollectionUtils.containsAll(source, notAll));
        assertTrue(CollectionUtils.containsAll(source, Collections.emptyList()));
    }

    @Test
    @DisplayName("测试 firstElement")
    void testFirstElement() {
        List<String> list = Arrays.asList("a", "b", "c");
        assertEquals("a", CollectionUtils.firstElement(list));
        assertNull(CollectionUtils.firstElement(null));
        assertNull(CollectionUtils.firstElement(Collections.emptyList()));
    }

    @Test
    @DisplayName("测试 lastElement")
    void testLastElement() {
        List<String> list = Arrays.asList("a", "b", "c");
        assertEquals("c", CollectionUtils.lastElement(list));
        assertNull(CollectionUtils.lastElement(null));
        assertNull(CollectionUtils.lastElement(Collections.emptyList()));
    }

    @Test
    @DisplayName("测试 merge")
    void testMerge() {
        List<String> list1 = Arrays.asList("a", "b");
        List<String> list2 = Arrays.asList("c", "d");
        List<String> merged = CollectionUtils.merge(list1, list2);
        assertEquals(4, merged.size());
        assertTrue(merged.containsAll(Arrays.asList("a", "b", "c", "d")));
    }

    @Test
    @DisplayName("测试 unmodifiableCollection")
    void testUnmodifiableCollection() {
        List<String> list = new ArrayList<>(Arrays.asList("a", "b"));
        Collection<String> unmodifiable = CollectionUtils.unmodifiableCollection(list);
        assertThrows(UnsupportedOperationException.class, () -> unmodifiable.add("c"));
        
        Collection<String> empty = CollectionUtils.unmodifiableCollection(null);
        assertTrue(empty.isEmpty());
    }

    @Test
    @DisplayName("测试 singletonSet")
    void testSingletonSet() {
        Set<String> set = CollectionUtils.singletonSet("a");
        assertEquals(1, set.size());
        assertTrue(set.contains("a"));
        assertThrows(UnsupportedOperationException.class, () -> set.add("b"));
    }

    @Test
    @DisplayName("测试 singletonList")
    void testSingletonList() {
        List<String> list = CollectionUtils.singletonList("a");
        assertEquals(1, list.size());
        assertEquals("a", list.get(0));
        assertThrows(UnsupportedOperationException.class, () -> list.add("b"));
    }

    @Test
    @DisplayName("测试 emptyCollection")
    void testEmptyCollection() {
        Collection<String> empty = CollectionUtils.emptyCollection();
        assertTrue(empty.isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> empty.add("a"));
    }
}

