package com.dtc.core.bootstrap.ioc;

import com.dtc.core.extensions.ExtensionBootstrap;
import com.dtc.core.extensions.ExtensionCreationManager;
import com.dtc.core.extensions.ExtensionLifecycleHandler;
import com.dtc.core.extensions.ExtensionLoader;
import com.dtc.core.extensions.ExtensionManager;
import com.dtc.core.extensions.ExtensionShutdownManager;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class ExtensionModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(ExtensionBootstrap.class).in(Singleton.class);
        bind(ExtensionLoader.class).in(Singleton.class);
        bind(ExtensionManager.class).in(Singleton.class);
        bind(ExtensionShutdownManager.class).in(Singleton.class);
        bind(ExtensionCreationManager.class).in(Singleton.class);
        bind(ExtensionLifecycleHandler.class).in(Singleton.class);
    }
}
