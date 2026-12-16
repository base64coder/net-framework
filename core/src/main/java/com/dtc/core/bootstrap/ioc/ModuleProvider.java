package com.dtc.core.bootstrap.ioc;

import java.util.Collection;

import com.google.inject.Module;

/**
 * 通过 {@link java.util.ServiceLoader} 动态追加 Guice {@link Module}。
 */
public interface ModuleProvider {

    Collection<? extends Module> getModules();
}

