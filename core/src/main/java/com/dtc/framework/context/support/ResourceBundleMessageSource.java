package com.dtc.framework.context.support;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.framework.context.MessageSource;

/**
 * 基于 {@link ResourceBundle} 的简单 {@link MessageSource} 实现。
 */
public class ResourceBundleMessageSource implements MessageSource {

    private String[] basenames = new String[0];
    private String defaultEncoding = "UTF-8";

    public void setBasenames(String... basenames) {
        this.basenames = basenames != null ? basenames : new String[0];
    }

    public void setDefaultEncoding(@NotNull String defaultEncoding) {
        this.defaultEncoding = defaultEncoding;
    }

    @Override
    @NotNull
    public String getMessage(@NotNull String code, @Nullable Object[] args, @NotNull String defaultMessage,
            @NotNull Locale locale) {
        for (String basename : basenames) {
            try {
                ResourceBundle bundle = ResourceBundle.getBundle(basename, locale);
                if (bundle.containsKey(code)) {
                    String pattern = bundle.getString(code);
                    if (args == null || args.length == 0) {
                        return pattern;
                    }
                    return java.text.MessageFormat.format(pattern, args);
                }
            } catch (MissingResourceException ignored) {
                // try next basename
            }
        }
        if (args == null || args.length == 0) {
            return defaultMessage;
        }
        try {
            return java.text.MessageFormat.format(defaultMessage, args);
        } catch (IllegalArgumentException e) {
            return defaultMessage;
        }
    }

    @SuppressWarnings("unused")
    public String getDefaultEncoding() {
        return defaultEncoding;
    }
}
