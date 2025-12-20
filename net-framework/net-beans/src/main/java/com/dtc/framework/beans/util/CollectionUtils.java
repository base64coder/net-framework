package com.dtc.framework.beans.util;

import com.dtc.api.annotations.Nullable;

import java.util.*;

/**
 * 集合工具类
 * 提供常用的集合操作方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class CollectionUtils {

    /**
     * 检查集合是否为空（null 或空集合）
     */
    public static boolean isEmpty(@Nullable Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    /**
     * 检查集合是否不为空
     */
    public static boolean isNotEmpty(@Nullable Collection<?> collection) {
        return !isEmpty(collection);
    }

    /**
     * 检查 Map 是否为空
     */
    public static boolean isEmptyMap(@Nullable Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    /**
     * 检查 Map 是否不为空
     */
    public static boolean isNotEmptyMap(@Nullable Map<?, ?> map) {
        return !isEmptyMap(map);
    }

    /**
     * 检查数组是否为空
     */
    public static boolean isEmptyArray(@Nullable Object[] array) {
        return array == null || array.length == 0;
    }

    /**
     * 检查数组是否不为空
     */
    public static boolean isNotEmptyArray(@Nullable Object[] array) {
        return !isEmptyArray(array);
    }

    /**
     * 将数组转换为 List
     */
    public static <T> List<T> arrayToList(@Nullable T[] array) {
        if (array == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(array));
    }

    /**
     * 将集合转换为数组
     */
    @Nullable
    public static <T> T[] toArray(@Nullable Collection<T> collection, @Nullable T[] array) {
        if (collection == null) {
            return array;
        }
        return collection.toArray(array);
    }

    /**
     * 查找集合中第一个匹配的元素
     */
    @Nullable
    public static <T> T findFirst(@Nullable Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (isEmpty(collection)) {
            return null;
        }
        return collection.stream()
                .filter(predicate)
                .findFirst()
                .orElse(null);
    }

    /**
     * 查找集合中所有匹配的元素
     */
    public static <T> List<T> findAll(@Nullable Collection<T> collection, java.util.function.Predicate<T> predicate) {
        if (isEmpty(collection)) {
            return new ArrayList<>();
        }
        List<T> result = new ArrayList<>();
        for (T element : collection) {
            if (predicate.test(element)) {
                result.add(element);
            }
        }
        return result;
    }

    /**
     * 检查集合是否包含指定元素
     */
    public static boolean contains(@Nullable Collection<?> collection, @Nullable Object element) {
        if (collection == null) {
            return false;
        }
        return collection.contains(element);
    }

    /**
     * 检查集合是否包含任何指定元素
     */
    public static boolean containsAny(@Nullable Collection<?> source, @Nullable Collection<?> candidates) {
        if (isEmpty(source) || isEmpty(candidates)) {
            return false;
        }
        for (Object candidate : candidates) {
            if (source.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查集合是否包含所有指定元素
     */
    public static boolean containsAll(@Nullable Collection<?> source, @Nullable Collection<?> candidates) {
        if (isEmpty(candidates)) {
            return true;
        }
        if (isEmpty(source)) {
            return false;
        }
        return source.containsAll(candidates);
    }

    /**
     * 获取集合的第一个元素
     */
    @Nullable
    public static <T> T firstElement(@Nullable List<T> list) {
        if (isEmpty(list)) {
            return null;
        }
        return list.get(0);
    }

    /**
     * 获取集合的最后一个元素
     */
    @Nullable
    public static <T> T lastElement(@Nullable List<T> list) {
        if (isEmpty(list)) {
            return null;
        }
        return list.get(list.size() - 1);
    }

    /**
     * 合并多个集合
     */
    @SafeVarargs
    public static <T> List<T> merge(@Nullable Collection<T>... collections) {
        List<T> result = new ArrayList<>();
        if (collections != null) {
            for (Collection<T> collection : collections) {
                if (isNotEmpty(collection)) {
                    result.addAll(collection);
                }
            }
        }
        return result;
    }

    /**
     * 将集合转换为不可变集合
     */
    public static <T> Collection<T> unmodifiableCollection(@Nullable Collection<T> collection) {
        if (collection == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableCollection(collection);
    }

    /**
     * 将 List 转换为不可变 List
     */
    public static <T> List<T> unmodifiableList(@Nullable List<T> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(list);
    }

    /**
     * 将 Set 转换为不可变 Set
     */
    public static <T> Set<T> unmodifiableSet(@Nullable Set<T> set) {
        if (set == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(set);
    }

    /**
     * 将 Map 转换为不可变 Map
     */
    public static <K, V> Map<K, V> unmodifiableMap(@Nullable Map<K, V> map) {
        if (map == null) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * 创建单元素集合
     */
    public static <T> Set<T> singletonSet(T element) {
        return Collections.singleton(element);
    }

    /**
     * 创建单元素 List
     */
    public static <T> List<T> singletonList(T element) {
        return Collections.singletonList(element);
    }

    /**
     * 创建空集合
     */
    public static <T> Collection<T> emptyCollection() {
        return Collections.emptyList();
    }

    /**
     * 创建空 List
     */
    public static <T> List<T> emptyList() {
        return Collections.emptyList();
    }

    /**
     * 创建空 Set
     */
    public static <T> Set<T> emptySet() {
        return Collections.emptySet();
    }

    /**
     * 创建空 Map
     */
    public static <K, V> Map<K, V> emptyMap() {
        return Collections.emptyMap();
    }
}

