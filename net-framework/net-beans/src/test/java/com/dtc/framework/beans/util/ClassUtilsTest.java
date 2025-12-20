package com.dtc.framework.beans.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ClassUtils 测试
 */
@DisplayName("类工具类测试")
class ClassUtilsTest {

    @Test
    @DisplayName("测试 getShortName")
    void testGetShortName() {
        assertNull(ClassUtils.getShortName((Class<?>) null));
        assertEquals("String", ClassUtils.getShortName(String.class));
        assertEquals("Integer", ClassUtils.getShortName(Integer.class));
        
        assertNull(ClassUtils.getShortName((String) null));
        assertEquals("String", ClassUtils.getShortName("java.lang.String"));
        assertEquals("Inner", ClassUtils.getShortName("com.example.Outer$Inner"));
    }

    @Test
    @DisplayName("测试 getPackageName")
    void testGetPackageName() {
        assertNull(ClassUtils.getPackageName((Class<?>) null));
        assertEquals("java.lang", ClassUtils.getPackageName(String.class));
        // String.class.getName() 返回 "java.lang.String"，所以包名应该是 "java.lang"
        assertEquals("java.lang", ClassUtils.getPackageName(String.class.getName()));
        
        assertNull(ClassUtils.getPackageName((String) null));
        assertEquals("java.lang", ClassUtils.getPackageName("java.lang.String"));
        assertEquals("", ClassUtils.getPackageName("String"));
    }

    @Test
    @DisplayName("测试 isPrimitive")
    void testIsPrimitive() {
        assertFalse(ClassUtils.isPrimitive(null));
        assertTrue(ClassUtils.isPrimitive(int.class));
        assertTrue(ClassUtils.isPrimitive(boolean.class));
        assertFalse(ClassUtils.isPrimitive(Integer.class));
        assertFalse(ClassUtils.isPrimitive(String.class));
    }

    @Test
    @DisplayName("测试 isPrimitiveOrWrapper")
    void testIsPrimitiveOrWrapper() {
        assertFalse(ClassUtils.isPrimitiveOrWrapper(null));
        assertTrue(ClassUtils.isPrimitiveOrWrapper(int.class));
        assertTrue(ClassUtils.isPrimitiveOrWrapper(Integer.class));
        assertFalse(ClassUtils.isPrimitiveOrWrapper(String.class));
    }

    @Test
    @DisplayName("测试 isPrimitiveWrapper")
    void testIsPrimitiveWrapper() {
        assertFalse(ClassUtils.isPrimitiveWrapper(null));
        assertTrue(ClassUtils.isPrimitiveWrapper(Integer.class));
        assertTrue(ClassUtils.isPrimitiveWrapper(Boolean.class));
        assertFalse(ClassUtils.isPrimitiveWrapper(int.class));
        assertFalse(ClassUtils.isPrimitiveWrapper(String.class));
    }

    @Test
    @DisplayName("测试 resolvePrimitiveIfNecessary")
    void testResolvePrimitiveIfNecessary() {
        assertEquals(Integer.class, ClassUtils.resolvePrimitiveIfNecessary(int.class));
        assertEquals(Boolean.class, ClassUtils.resolvePrimitiveIfNecessary(boolean.class));
        assertEquals(String.class, ClassUtils.resolvePrimitiveIfNecessary(String.class));
        assertNull(ClassUtils.resolvePrimitiveIfNecessary(null));
    }

    @Test
    @DisplayName("测试 isArray")
    void testIsArray() {
        assertFalse(ClassUtils.isArray(null));
        assertTrue(ClassUtils.isArray(int[].class));
        assertTrue(ClassUtils.isArray(String[].class));
        assertFalse(ClassUtils.isArray(String.class));
    }

    @Test
    @DisplayName("测试 getComponentType")
    void testGetComponentType() {
        assertNull(ClassUtils.getComponentType(null));
        assertEquals(int.class, ClassUtils.getComponentType(int[].class));
        assertEquals(String.class, ClassUtils.getComponentType(String[].class));
        assertNull(ClassUtils.getComponentType(String.class));
    }

    @Test
    @DisplayName("测试 isInterface")
    void testIsInterface() {
        assertFalse(ClassUtils.isInterface(null));
        assertTrue(ClassUtils.isInterface(List.class));
        assertFalse(ClassUtils.isInterface(String.class));
    }

    @Test
    @DisplayName("测试 isAbstract")
    void testIsAbstract() {
        assertFalse(ClassUtils.isAbstract(null));
        // 测试抽象类
        assertTrue(ClassUtils.isAbstract(Number.class));
        assertFalse(ClassUtils.isAbstract(String.class));
    }

    @Test
    @DisplayName("测试 isConcrete")
    void testIsConcrete() {
        assertFalse(ClassUtils.isConcrete(null));
        assertTrue(ClassUtils.isConcrete(String.class));
        assertFalse(ClassUtils.isConcrete(List.class)); // 接口
    }

    @Test
    @DisplayName("测试 isInstantiable")
    void testIsInstantiable() {
        assertFalse(ClassUtils.isInstantiable(null));
        assertTrue(ClassUtils.isInstantiable(String.class));
        assertFalse(ClassUtils.isInstantiable(List.class)); // 接口
        assertFalse(ClassUtils.isInstantiable(int.class)); // 基本类型
        assertFalse(ClassUtils.isInstantiable(int[].class)); // 数组
    }

    @Test
    @DisplayName("测试 isAssignable")
    void testIsAssignable() {
        assertFalse(ClassUtils.isAssignable(null, String.class));
        assertFalse(ClassUtils.isAssignable(String.class, null));
        assertTrue(ClassUtils.isAssignable(Object.class, String.class));
        assertTrue(ClassUtils.isAssignable(String.class, String.class));
        assertFalse(ClassUtils.isAssignable(String.class, Integer.class));
        
        // 基本类型测试
        assertTrue(ClassUtils.isAssignable(int.class, int.class));
    }

    @Test
    @DisplayName("测试 isAssignableValue")
    void testIsAssignableValue() {
        assertTrue(ClassUtils.isAssignableValue(Object.class, "test"));
        assertTrue(ClassUtils.isAssignableValue(String.class, "test"));
        assertFalse(ClassUtils.isAssignableValue(String.class, 123));
        assertFalse(ClassUtils.isAssignableValue(int.class, null));
        assertTrue(ClassUtils.isAssignableValue(Integer.class, null));
    }

    @Test
    @DisplayName("测试 getAllInterfaces")
    void testGetAllInterfaces() {
        Class<?>[] interfaces = ClassUtils.getAllInterfaces(String.class);
        assertNotNull(interfaces);
        
        Class<?>[] nullInterfaces = ClassUtils.getAllInterfaces(null);
        assertEquals(0, nullInterfaces.length);
    }

    @Test
    @DisplayName("测试 getAllSuperclasses")
    void testGetAllSuperclasses() {
        List<Class<?>> superclasses = ClassUtils.getAllSuperclasses(String.class);
        assertNotNull(superclasses);
        
        List<Class<?>> nullSuperclasses = ClassUtils.getAllSuperclasses(null);
        assertTrue(nullSuperclasses.isEmpty());
    }

    @Test
    @DisplayName("测试 forName")
    void testForName() throws ClassNotFoundException {
        assertEquals(String.class, ClassUtils.forName("java.lang.String"));
        assertEquals(int.class, ClassUtils.forName("int"));
        assertThrows(ClassNotFoundException.class, () -> ClassUtils.forName("NonExistentClass"));
    }

    @Test
    @DisplayName("测试 isJavaLanguageClass")
    void testIsJavaLanguageClass() {
        assertFalse(ClassUtils.isJavaLanguageClass(null));
        assertTrue(ClassUtils.isJavaLanguageClass(String.class));
        assertTrue(ClassUtils.isJavaLanguageClassName("java.lang.String"));
        assertFalse(ClassUtils.isJavaLanguageClassName("com.example.Test"));
    }

    @Test
    @DisplayName("测试 convertClassNameToResourcePath")
    void testConvertClassNameToResourcePath() {
        assertNull(ClassUtils.convertClassNameToResourcePath(null));
        assertEquals("java/lang/String", ClassUtils.convertClassNameToResourcePath("java.lang.String"));
        assertEquals("String", ClassUtils.convertClassNameToResourcePath("String"));
    }

    @Test
    @DisplayName("测试 convertResourcePathToClassName")
    void testConvertResourcePathToClassName() {
        assertNull(ClassUtils.convertResourcePathToClassName(null));
        assertEquals("java.lang.String", ClassUtils.convertResourcePathToClassName("java/lang/String"));
        assertEquals("String", ClassUtils.convertResourcePathToClassName("String"));
    }

    @Test
    @DisplayName("测试 hasDefaultConstructor")
    void testHasDefaultConstructor() {
        assertFalse(ClassUtils.hasDefaultConstructor(null));
        assertTrue(ClassUtils.hasDefaultConstructor(String.class));
        // Integer 类没有公共默认构造函数，但可以通过反射访问私有构造函数
        // 这里我们只测试有公共默认构造函数的类
        assertTrue(ClassUtils.hasDefaultConstructor(java.util.ArrayList.class));
    }

    @Test
    @DisplayName("测试 getDescriptiveType")
    void testGetDescriptiveType() {
        assertNull(ClassUtils.getDescriptiveType(null));
        assertEquals("java.lang.String", ClassUtils.getDescriptiveType("test"));
        assertTrue(ClassUtils.getDescriptiveType(new int[0]).contains("int"));
        assertTrue(ClassUtils.getDescriptiveType(new String[0]).contains("String"));
    }
}

