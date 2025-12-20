package com.dtc.core.bootstrap.ioc;

import com.dtc.core.diagnostic.DiagnosticService;
import com.dtc.core.diagnostic.HealthChecker;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 诊断模块
 * 绑定诊断服务和健康检查器
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class DiagnosticModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定诊断服务
        bind(DiagnosticService.class).asEagerSingleton();

        // 绑定健康检查器
        bind(HealthChecker.class).asEagerSingleton();
    }
}
