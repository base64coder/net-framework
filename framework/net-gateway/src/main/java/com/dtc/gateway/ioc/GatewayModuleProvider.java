package com.dtc.gateway.ioc;

import com.dtc.core.bootstrap.ioc.ModuleProvider;
import com.google.inject.Module;

import java.util.Collection;
import java.util.List;

/**
 * {@link java.util.ServiceLoader} 自动发现入口，向 {@code IoCContainerFactory} 注册 {@link GatewayModule}。
 */
public class GatewayModuleProvider implements ModuleProvider {

    @Override
    public Collection<? extends Module> getModules() {
        return List.of(new GatewayModule());
    }
}
