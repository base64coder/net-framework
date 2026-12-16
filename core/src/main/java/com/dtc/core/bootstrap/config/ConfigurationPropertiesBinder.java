package com.dtc.core.bootstrap.config;

import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.util.Locale;

import com.dtc.api.annotations.NotNull;
import com.dtc.framework.annotations.ConfigurationProperties;

/**
 * 将 {@link ConfigurationService} 中的平面配置绑定到带 {@link ConfigurationProperties} 的 POJO（JavaBean 约定）。
 */
public final class ConfigurationPropertiesBinder {

    private ConfigurationPropertiesBinder() {
    }

    public static <T> T bind(@NotNull ConfigurationService configurationService, @NotNull Class<T> configClass) {
        ConfigurationProperties ann = configClass.getAnnotation(ConfigurationProperties.class);
        if (ann == null) {
            throw new IllegalArgumentException("Missing @ConfigurationProperties on " + configClass.getName());
        }
        return bind(configurationService, configClass, ann.prefix());
    }

    /**
     * 将最新配置写回已有实例（用于 {@link RefreshScope} 热刷新）。
     */
    public static <T> void rebind(@NotNull ConfigurationService configurationService,
                                  @NotNull T instance,
                                  @NotNull Class<T> configClass) {
        ConfigurationProperties ann = configClass.getAnnotation(ConfigurationProperties.class);
        if (ann == null) {
            throw new IllegalArgumentException("Missing @ConfigurationProperties on " + configClass.getName());
        }
        rebind(configurationService, instance, configClass, ann.prefix());
    }

    public static <T> void rebind(@NotNull ConfigurationService configurationService,
                                  @NotNull T instance,
                                  @NotNull Class<T> configClass,
                                  @NotNull String prefix) {
        try {
            BeanInfo info = Introspector.getBeanInfo(configClass, Object.class);
            for (PropertyDescriptor pd : info.getPropertyDescriptors()) {
                if ("class".equals(pd.getName())) {
                    continue;
                }
                Method write = pd.getWriteMethod();
                if (write == null) {
                    continue;
                }
                String name = pd.getName();
                String raw = firstNonNull(
                        configurationService.getConfiguration(prefix + "." + toKebabCase(name)),
                        configurationService.getConfiguration(prefix + "." + name));
                if (raw == null) {
                    continue;
                }
                raw = unquote(raw.trim());
                Class<?> type = pd.getPropertyType();
                Object coerced = coerce(raw, type, prefix + "." + name);
                write.invoke(instance, coerced);
            }
        } catch (IntrospectionException e) {
            throw new IllegalStateException("Failed to introspect " + configClass.getName(), e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to rebind " + configClass.getName(), e);
        }
    }

    public static <T> T bind(@NotNull ConfigurationService configurationService,
                             @NotNull Class<T> configClass,
                             @NotNull String prefix) {
        try {
            T instance = configClass.getDeclaredConstructor().newInstance();
            BeanInfo info = Introspector.getBeanInfo(configClass, Object.class);
            for (PropertyDescriptor pd : info.getPropertyDescriptors()) {
                if ("class".equals(pd.getName())) {
                    continue;
                }
                Method write = pd.getWriteMethod();
                if (write == null) {
                    continue;
                }
                String name = pd.getName();
                String raw = firstNonNull(
                        configurationService.getConfiguration(prefix + "." + toKebabCase(name)),
                        configurationService.getConfiguration(prefix + "." + name));
                if (raw == null) {
                    continue;
                }
                raw = unquote(raw.trim());
                Class<?> type = pd.getPropertyType();
                Object coerced = coerce(raw, type, prefix + "." + name);
                write.invoke(instance, coerced);
            }
            return instance;
        } catch (IntrospectionException e) {
            throw new IllegalStateException("Failed to introspect " + configClass.getName(), e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to bind " + configClass.getName(), e);
        }
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    static String toKebabCase(String camelCase) {
        if (camelCase == null || camelCase.isEmpty()) {
            return camelCase;
        }
        return camelCase.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
    }

    private static String unquote(String s) {
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static Object coerce(String raw, Class<?> type, String keyForError) {
        try {
            if (type == String.class) {
                return raw;
            }
            if (type == int.class || type == Integer.class) {
                return Integer.parseInt(raw);
            }
            if (type == long.class || type == Long.class) {
                return Long.parseLong(raw);
            }
            if (type == boolean.class || type == Boolean.class) {
                return Boolean.parseBoolean(raw);
            }
            if (type == double.class || type == Double.class) {
                return Double.parseDouble(raw);
            }
            if (type == float.class || type == Float.class) {
                return Float.parseFloat(raw);
            }
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid value for " + keyForError + ": " + raw, e);
        }
        throw new IllegalArgumentException("Unsupported property type " + type.getName() + " for " + keyForError);
    }
}
