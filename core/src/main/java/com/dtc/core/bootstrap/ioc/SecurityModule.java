package com.dtc.core.bootstrap.ioc;

import com.dtc.core.security.AuthenticationService;
import com.dtc.core.security.AuthorizationService;
import com.dtc.core.security.SecurityManager;
import com.dtc.framework.beans.module.AbstractModule;

/**
 * 安全模块
 * 配置安全相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class SecurityModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定安全管理器
        bind(SecurityManager.class).asEagerSingleton();

        // 绑定认证服务
        bind(AuthenticationService.class).asEagerSingleton();

        // 绑定授权服务
        bind(AuthorizationService.class).asEagerSingleton();
    }
}
