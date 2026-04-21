package com.dtc.core.bootstrap.ioc;

import com.dtc.core.bootstrap.launcher.NetworkServiceLauncher;
import com.dtc.core.bootstrap.launcher.StartupBanner;
import com.dtc.core.bootstrap.launcher.StartupHook;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.multibindings.Multibinder;

/**
 * 网络服务主模块：绑定启动与网络服务启动器（扩展相关绑定见 {@link ExtensionModule}）。
 */
public class NetworkServiceMainModule extends AbstractModule {

    @Override
    protected void configure() {
        Multibinder.newSetBinder(binder(), StartupHook.class);
        bind(StartupBanner.class).in(Singleton.class);
        bind(NetworkServiceLauncher.class).in(Singleton.class);
    }
}
