package com.dtc.framework.beans.module.matcher;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

/**
 * Guice Matchers 兼容类
 * 提供与 Google Guice Matchers 相同的 API，用于 AOP 拦截器配置
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class Matchers {
    
    private Matchers() {
        // 工具类，禁止实例化
    }
    
    /**
     * 匹配所有类和方法
     */
    public static Matcher any() {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return true;
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return true;
            }
        };
    }
    
    /**
     * 匹配带有指定注解的类
     */
    public static Matcher annotatedWith(Class<? extends Annotation> annotationType) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return clazz != null && clazz.isAnnotationPresent(annotationType);
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                if (method == null) {
                    return false;
                }
                // 检查方法上的注解
                if (method.isAnnotationPresent(annotationType)) {
                    return true;
                }
                // 检查目标类上的注解
                if (targetClass != null && targetClass.isAnnotationPresent(annotationType)) {
                    return true;
                }
                // 处理代理：检查目标类的方法
                if (targetClass != null && targetClass != method.getDeclaringClass()) {
                    try {
                        Method targetMethod = targetClass.getMethod(method.getName(), method.getParameterTypes());
                        if (targetMethod.isAnnotationPresent(annotationType)) {
                            return true;
                        }
                    } catch (NoSuchMethodException e) {
                        // 忽略
                    }
                }
                return false;
            }
        };
    }
    
    /**
     * 匹配指定名称的方法
     */
    public static Matcher named(String methodName) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return true; // 类匹配器总是返回 true
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return method != null && method.getName().equals(methodName);
            }
        };
    }
    
    /**
     * 匹配指定返回类型的方法
     */
    public static Matcher returns(Class<?> returnType) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return true;
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return method != null && returnType.isAssignableFrom(method.getReturnType());
            }
        };
    }
    
    /**
     * 匹配指定参数类型的方法
     */
    public static Matcher takesArguments(Class<?>... parameterTypes) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return true;
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                if (method == null) {
                    return false;
                }
                Class<?>[] methodParams = method.getParameterTypes();
                if (methodParams.length != parameterTypes.length) {
                    return false;
                }
                for (int i = 0; i < parameterTypes.length; i++) {
                    if (!parameterTypes[i].isAssignableFrom(methodParams[i])) {
                        return false;
                    }
                }
                return true;
            }
        };
    }
    
    /**
     * 匹配指定数量的参数
     */
    public static Matcher takesArguments(int argumentCount) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return true;
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return method != null && method.getParameterCount() == argumentCount;
            }
        };
    }
    
    /**
     * 匹配指定类型的子类
     */
    public static Matcher subclassesOf(Class<?> superclass) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return clazz != null && superclass.isAssignableFrom(clazz);
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return targetClass != null && superclass.isAssignableFrom(targetClass);
            }
        };
    }
    
    /**
     * 逻辑与：两个匹配器都匹配
     */
    public static Matcher and(Matcher a, Matcher b) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return a.matches(clazz) && b.matches(clazz);
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return a.matches(method, targetClass) && b.matches(method, targetClass);
            }
        };
    }
    
    /**
     * 逻辑或：任一匹配器匹配
     */
    public static Matcher or(Matcher a, Matcher b) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return a.matches(clazz) || b.matches(clazz);
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return a.matches(method, targetClass) || b.matches(method, targetClass);
            }
        };
    }
    
    /**
     * 逻辑非：匹配器不匹配
     */
    public static Matcher not(Matcher matcher) {
        return new Matcher() {
            @Override
            public boolean matches(Class<?> clazz) {
                return !matcher.matches(clazz);
            }
            
            @Override
            public boolean matches(Method method, Class<?> targetClass) {
                return !matcher.matches(method, targetClass);
            }
        };
    }
}

