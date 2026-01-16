package com.dtc.net.cluster;

import com.dtc.core.bootstrap.ioc.ModuleProvider;
import com.dtc.framework.beans.module.Module;
import java.util.Collection;
import java.util.Collections;

/**
 * 分布式模块提供者
 * 通过 ServiceLoader 机制自动加载
 */
public class DistributedModuleProvider implements ModuleProvider {
    @Override
    public Collection<Module> getModules() {
        return Collections.singletonList(new DistributedModule());
    }
}

