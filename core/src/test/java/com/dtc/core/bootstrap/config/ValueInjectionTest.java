package com.dtc.core.bootstrap.config;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 原测试依赖自研容器的 {@code @Value} 绑定；迁移 Guice 后需另行实现配置绑定策略。
 */
@Disabled("自研容器 @Value 绑定已移除；待基于 Guice 的配置扩展或显式绑定后再启用")
class ValueInjectionTest {

    @Test
    @DisplayName("占位：待 Guice 化 @Value 后恢复")
    void placeholder() {
    }
}
