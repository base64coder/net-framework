package com.dtc.net.http.mvc;

import java.util.List;

import com.dtc.core.bootstrap.ioc.ModuleProvider;
import com.google.inject.Module;

/**
 * 将 {@link MvcHttpDispatchModule} 注册到内核 IoC（与 {@code core} 中默认路由派发并存时，
 * 由 {@link com.dtc.core.bootstrap.ioc.HttpDispatchModuleProvider} 探测本类是否在 classpath 上并跳过默认绑定）。
 */
public final class MvcHttpDispatchModuleProvider implements ModuleProvider {

    @Override
    public List<Module> getModules() {
        return List.of(new MvcHttpDispatchModule());
    }
}
