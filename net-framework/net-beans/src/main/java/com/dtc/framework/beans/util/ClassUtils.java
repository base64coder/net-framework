package com.dtc.framework.beans.util;

import com.dtc.api.annotations.Nullable;

import java.util.*;

/**
 * 类工具类
 * 提供常用的类操作方法
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ClassUtils {

    /** 基本类型到包装类型的映射 */
    private static final Map<Class<?>, Class<?>> primitiveTypeToWrapperMap = new HashMap<>(16);
    
    /** 包装类型到基本类型的映射 */
    private static final Map<Class<?>, Class<?>> wrapperTypeToPrimitiveMap = new HashMap<>(16);

    static {
        primitiveTypeToWrapperMap.put(boolean.class, Boolean.class);
        primitiveTypeToWrapperMap.put(byte.class, Byte.class);
        primitiveTypeToWrapperMap.put(char.class, Character.class);
        primitiveTypeToWrapperMap.put(double.class, Double.class);
        primitiveTypeToWrapperMap.put(float.class, Float.class);
        primitiveTypeToWrapperMap.put(int.class, Integer.class);
        primitiveTypeToWrapperMap.put(long.class, Long.class);
        primitiveTypeToWrapperMap.put(short.class, Short.class);
        primitiveTypeToWrapperMap.put(void.class, Void.class);

        for (Map.Entry<Class<?>, Class<?>> entry : primitiveTypeToWrapperMap.entrySet()) {
            wrapperTypeToPrimitiveMap.put(entry.getValue(), entry.getKey());
        }
    }

    /**
     * 获取类的简单名称（去除包名）
     */
    @Nullable
    public static String getShortName(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return null;
        }
        return clazz.getSimpleName();
    }

    /**
     * 获取类的简单名称（去除包名）
     */
    @Nullable
    public static String getShortName(@Nullable String className) {
        if (className == null) {
            return null;
        }
        // 先处理内部类（$）
        int dollarIndex = className.lastIndexOf('$');
        if (dollarIndex != -1) {
            className = className.substring(dollarIndex + 1);
        }
        // 再处理包名（.）
        int lastDotIndex = className.lastIndexOf('.');
        return (lastDotIndex != -1 ? className.substring(lastDotIndex + 1) : className);
    }

    /**
     * 获取类的包名
     */
    @Nullable
    public static String getPackageName(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return null;
        }
        return getPackageName(clazz.getName());
    }

    /**
     * 获取类的包名
     */
    @Nullable
    public static String getPackageName(@Nullable String fqClassName) {
        if (fqClassName == null) {
            return null;
        }
        int lastDotIndex = fqClassName.lastIndexOf('.');
        if (lastDotIndex == -1) {
            return "";
        }
        return fqClassName.substring(0, lastDotIndex);
    }

    /**
     * 获取类的限定名称（包含包名）
     */
    @Nullable
    public static String getQualifiedName(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return null;
        }
        return clazz.getName();
    }

    /**
     * 检查类是否为基本类型
     */
    public static boolean isPrimitive(@Nullable Class<?> clazz) {
        return clazz != null && clazz.isPrimitive();
    }

    /**
     * 检查类是否为基本类型或包装类型
     */
    public static boolean isPrimitiveOrWrapper(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return false;
        }
        return clazz.isPrimitive() || isPrimitiveWrapper(clazz);
    }

    /**
     * 检查类是否为基本类型的包装类型
     */
    public static boolean isPrimitiveWrapper(@Nullable Class<?> clazz) {
        return clazz != null && wrapperTypeToPrimitiveMap.containsKey(clazz);
    }

    /**
     * 将基本类型转换为包装类型
     */
    @Nullable
    public static Class<?> resolvePrimitiveIfNecessary(@Nullable Class<?> clazz) {
        if (clazz == null || !clazz.isPrimitive()) {
            return clazz;
        }
        Class<?> resolved = primitiveTypeToWrapperMap.get(clazz);
        return (resolved != null ? resolved : clazz);
    }

    /**
     * 检查类是否为数组类型
     */
    public static boolean isArray(@Nullable Class<?> clazz) {
        return clazz != null && clazz.isArray();
    }

    /**
     * 获取数组的组件类型
     */
    @Nullable
    public static Class<?> getComponentType(@Nullable Class<?> arrayClass) {
        if (arrayClass == null || !arrayClass.isArray()) {
            return null;
        }
        return arrayClass.getComponentType();
    }

    /**
     * 检查类是否为内部类
     */
    public static boolean isInnerClass(@Nullable Class<?> clazz) {
        return clazz != null && !clazz.isPrimitive() && 
               clazz.getEnclosingClass() != null && !clazz.isEnum();
    }

    /**
     * 检查类是否为接口
     */
    public static boolean isInterface(@Nullable Class<?> clazz) {
        return clazz != null && clazz.isInterface();
    }

    /**
     * 检查类是否为抽象类
     */
    public static boolean isAbstract(@Nullable Class<?> clazz) {
        return clazz != null && (clazz.getModifiers() & java.lang.reflect.Modifier.ABSTRACT) != 0;
    }

    /**
     * 检查类是否为具体类（非接口、非抽象）
     */
    public static boolean isConcrete(@Nullable Class<?> clazz) {
        return clazz != null && !clazz.isInterface() && !isAbstract(clazz);
    }

    /**
     * 检查类是否可实例化（非接口、非抽象、非基本类型）
     */
    public static boolean isInstantiable(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return false;
        }
        return !clazz.isInterface() && !clazz.isPrimitive() && 
               !isAbstract(clazz) && !clazz.isEnum() && !clazz.isArray();
    }

    /**
     * 检查类是否可赋值给指定类型
     */
    public static boolean isAssignable(@Nullable Class<?> lhsType, @Nullable Class<?> rhsType) {
        if (lhsType == null || rhsType == null) {
            return false;
        }
        if (lhsType.isAssignableFrom(rhsType)) {
            return true;
        }
        if (lhsType.isPrimitive()) {
            Class<?> resolvedPrimitive = primitiveTypeToWrapperMap.get(lhsType);
            if (resolvedPrimitive != null && resolvedPrimitive.isAssignableFrom(rhsType)) {
                return true;
            }
        } else if (rhsType.isPrimitive()) {
            Class<?> resolvedPrimitive = primitiveTypeToWrapperMap.get(rhsType);
            if (resolvedPrimitive != null && lhsType.isAssignableFrom(resolvedPrimitive)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查类是否可赋值给指定类型（考虑基本类型）
     */
    public static boolean isAssignableValue(@Nullable Class<?> type, @Nullable Object value) {
        if (value == null) {
            return !isPrimitive(type);
        }
        return isAssignable(type, value.getClass());
    }

    /**
     * 获取类的所有接口（包括继承的接口）
     */
    public static Class<?>[] getAllInterfaces(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return new Class[0];
        }
        Set<Class<?>> interfaces = new LinkedHashSet<>();
        getAllInterfaces(clazz, interfaces);
        return interfaces.toArray(new Class[0]);
    }

    /**
     * 递归获取类的所有接口
     */
    private static void getAllInterfaces(Class<?> clazz, Set<Class<?>> interfaces) {
        if (clazz == null || clazz == Object.class) {
            return;
        }
        Class<?>[] ifcs = clazz.getInterfaces();
        for (Class<?> ifc : ifcs) {
            interfaces.add(ifc);
            getAllInterfaces(ifc, interfaces);
        }
        getAllInterfaces(clazz.getSuperclass(), interfaces);
    }

    /**
     * 获取类的所有父类
     */
    public static List<Class<?>> getAllSuperclasses(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return Collections.emptyList();
        }
        List<Class<?>> classes = new ArrayList<>();
        Class<?> superclass = clazz.getSuperclass();
        while (superclass != null && superclass != Object.class) {
            classes.add(superclass);
            superclass = superclass.getSuperclass();
        }
        return classes;
    }

    /**
     * 根据类名加载类
     */
    @Nullable
    public static Class<?> forName(@Nullable String name, @Nullable ClassLoader classLoader) throws ClassNotFoundException {
        if (name == null) {
            return null;
        }
        ClassLoader clToUse = classLoader;
        if (clToUse == null) {
            clToUse = getDefaultClassLoader();
        }
        try {
            return Class.forName(name, false, clToUse);
        } catch (ClassNotFoundException ex) {
            // 尝试基本类型
            Class<?> primitiveType = getPrimitiveType(name);
            if (primitiveType != null) {
                return primitiveType;
            }
            throw ex;
        }
    }

    /**
     * 根据类名加载类（使用默认类加载器）
     */
    @Nullable
    public static Class<?> forName(@Nullable String name) throws ClassNotFoundException {
        return forName(name, getDefaultClassLoader());
    }

    /**
     * 获取基本类型
     */
    @Nullable
    private static Class<?> getPrimitiveType(String name) {
        switch (name) {
            case "boolean": return boolean.class;
            case "byte": return byte.class;
            case "char": return char.class;
            case "double": return double.class;
            case "float": return float.class;
            case "int": return int.class;
            case "long": return long.class;
            case "short": return short.class;
            case "void": return void.class;
            default: return null;
        }
    }

    /**
     * 获取默认类加载器
     */
    @Nullable
    public static ClassLoader getDefaultClassLoader() {
        ClassLoader cl = null;
        try {
            cl = Thread.currentThread().getContextClassLoader();
        } catch (Throwable ex) {
            // 无法访问线程上下文类加载器
        }
        if (cl == null) {
            cl = ClassUtils.class.getClassLoader();
            if (cl == null) {
                try {
                    cl = ClassLoader.getSystemClassLoader();
                } catch (Throwable ex) {
                    // 无法访问系统类加载器
                }
            }
        }
        return cl;
    }

    /**
     * 检查类是否为 Java 语言类（java.* 包）
     */
    public static boolean isJavaLanguageClass(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return false;
        }
        String className = clazz.getName();
        return isJavaLanguageClassName(className);
    }

    /**
     * 检查类名是否为 Java 语言类
     */
    public static boolean isJavaLanguageClassName(@Nullable String className) {
        if (className == null) {
            return false;
        }
        return className.startsWith("java.") || className.startsWith("javax.");
    }

    /**
     * 获取类的资源路径
     */
    @Nullable
    public static String convertClassNameToResourcePath(@Nullable String className) {
        if (className == null) {
            return null;
        }
        return className.replace('.', '/');
    }

    /**
     * 将资源路径转换为类名
     */
    @Nullable
    public static String convertResourcePathToClassName(@Nullable String resourcePath) {
        if (resourcePath == null) {
            return null;
        }
        return resourcePath.replace('/', '.');
    }

    /**
     * 检查类是否有默认构造函数
     */
    public static boolean hasDefaultConstructor(@Nullable Class<?> clazz) {
        if (clazz == null) {
            return false;
        }
        try {
            clazz.getDeclaredConstructor();
            return true;
        } catch (NoSuchMethodException ex) {
            return false;
        }
    }

    /**
     * 获取数组类的名称
     */
    @Nullable
    public static String getDescriptiveType(@Nullable Object value) {
        if (value == null) {
            return null;
        }
        Class<?> clazz = value.getClass();
        if (clazz.isArray()) {
            StringBuilder sb = new StringBuilder();
            Class<?> componentType = clazz;
            int dimensions = 0;
            while (componentType.isArray()) {
                dimensions++;
                componentType = componentType.getComponentType();
            }
            sb.append(componentType.getName());
            for (int i = 0; i < dimensions; i++) {
                sb.append("[]");
            }
            return sb.toString();
        }
        return clazz.getName();
    }
}

