package com.dtc.framework.context.support;

import com.dtc.framework.context.MessageSource;
import com.dtc.api.annotations.Nullable;

import java.text.MessageFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MessageSource 实现
 * 使用指定的基名访问资源包
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ResourceBundleMessageSource implements MessageSource {
    
    @Nullable
    private String[] basenames;
    
    @Nullable
    private String defaultEncoding = "UTF-8";
    
    @Nullable
    private ClassLoader bundleClassLoader;
    
    private final Map<String, Map<Locale, ResourceBundle>> cachedResourceBundles = new ConcurrentHashMap<>();
    
    private final Map<ResourceBundle, Map<String, Map<Locale, MessageFormat>>> cachedMessageFormats = new ConcurrentHashMap<>();
    
    public void setBasenames(String... basenames) {
        this.basenames = basenames;
    }
    
    public void setDefaultEncoding(@Nullable String defaultEncoding) {
        this.defaultEncoding = defaultEncoding;
    }
    
    public void setBundleClassLoader(@Nullable ClassLoader bundleClassLoader) {
        this.bundleClassLoader = bundleClassLoader;
    }
    
    @Override
    @Nullable
    public String getMessage(String code, @Nullable Object[] args, @Nullable String defaultMessage, @Nullable Locale locale) {
        if (basenames == null || basenames.length == 0) {
            return defaultMessage;
        }
        
        Locale localeToUse = (locale != null ? locale : Locale.getDefault());
        
        for (String basename : basenames) {
            ResourceBundle bundle = getResourceBundle(basename, localeToUse);
            if (bundle != null) {
                String message = getStringOrNull(bundle, code);
                if (message != null) {
                    return formatMessage(message, args, localeToUse, bundle);
                }
            }
        }
        
        return defaultMessage;
    }
    
    @Override
    public String getMessage(String code, @Nullable Object[] args, @Nullable Locale locale) throws MessageSource.NoSuchMessageException {
        String message = getMessage(code, args, null, locale);
        if (message == null) {
            throw new MessageSource.NoSuchMessageException(code, locale != null ? locale : Locale.getDefault());
        }
        return message;
    }
    
    @Override
    public String getMessage(MessageSource.MessageSourceResolvable resolvable, @Nullable Locale locale) throws MessageSource.NoSuchMessageException {
        Locale localeToUse = (locale != null ? locale : Locale.getDefault());
        
        String[] codes = resolvable.getCodes();
        if (codes != null) {
            for (String code : codes) {
                String message = getMessage(code, resolvable.getArguments(), null, localeToUse);
                if (message != null) {
                    return message;
                }
            }
        }
        
        String defaultMessage = resolvable.getDefaultMessage();
        if (defaultMessage != null) {
            return formatMessage(defaultMessage, resolvable.getArguments(), localeToUse, null);
        }
        
        throw new MessageSource.NoSuchMessageException(codes != null && codes.length > 0 ? codes[0] : "unknown", localeToUse);
    }
    
    @Nullable
    protected ResourceBundle getResourceBundle(String basename, Locale locale) {
        Map<Locale, ResourceBundle> localeMap = cachedResourceBundles.computeIfAbsent(basename, k -> new ConcurrentHashMap<>());
        return localeMap.computeIfAbsent(locale, l -> {
            try {
                ClassLoader classLoader = (bundleClassLoader != null ? bundleClassLoader : getDefaultClassLoader());
                if (classLoader != null) {
                    return ResourceBundle.getBundle(basename, locale, classLoader);
                } else {
                    return ResourceBundle.getBundle(basename, locale);
                }
            } catch (MissingResourceException ex) {
                return null;
            }
        });
    }
    
    @Nullable
    private String getStringOrNull(ResourceBundle bundle, String key) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException ex) {
            return null;
        }
    }
    
    private String formatMessage(String message, @Nullable Object[] args, Locale locale, @Nullable ResourceBundle bundle) {
        if (args == null || args.length == 0) {
            return message;
        }
        
        MessageFormat messageFormat = getMessageFormat(message, locale, bundle);
        return messageFormat.format(args);
    }
    
    private MessageFormat getMessageFormat(String message, Locale locale, @Nullable ResourceBundle bundle) {
        if (bundle == null) {
            return new MessageFormat(message, locale);
        }
        
        Map<String, Map<Locale, MessageFormat>> codeMap = cachedMessageFormats.computeIfAbsent(bundle, k -> new ConcurrentHashMap<>());
        Map<Locale, MessageFormat> localeMap = codeMap.computeIfAbsent(message, k -> new ConcurrentHashMap<>());
        return localeMap.computeIfAbsent(locale, l -> new MessageFormat(message, l));
    }
    
    @Nullable
    private static ClassLoader getDefaultClassLoader() {
        ClassLoader cl = null;
        try {
            cl = Thread.currentThread().getContextClassLoader();
        } catch (Throwable ex) {
            // 无法访问线程上下文类加载器
        }
        if (cl == null) {
            cl = ResourceBundleMessageSource.class.getClassLoader();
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
}

