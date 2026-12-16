package com.dtc.framework.context.env;

import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.framework.beans.env.Environment;

/**
 * 默认环境：系统属性 + 环境变量。
 */
public class StandardEnvironment implements Environment {

    @Override
    @Nullable
    public String getProperty(String key) {
        if (key == null) {
            return null;
        }
        String v = System.getProperty(key);
        if (v != null) {
            return v;
        }
        return System.getenv(ConfigurationService.toEnvironmentVariableName(key));
    }
}
