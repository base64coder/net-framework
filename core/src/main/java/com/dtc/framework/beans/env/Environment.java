package com.dtc.framework.beans.env;

import com.dtc.api.annotations.Nullable;

/**
 * 最小运行环境抽象，供条件注解读取属性。
 */
public interface Environment {

    @Nullable
    String getProperty(String key);
}
