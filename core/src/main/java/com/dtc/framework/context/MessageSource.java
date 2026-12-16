package com.dtc.framework.context;

import java.util.Locale;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

public interface MessageSource {

    @NotNull
    String getMessage(@NotNull String code, @Nullable Object[] args, @NotNull String defaultMessage, @NotNull Locale locale);
}
