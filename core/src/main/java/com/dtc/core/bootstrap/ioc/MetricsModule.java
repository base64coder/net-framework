package com.dtc.core.bootstrap.ioc;

import com.dtc.core.metrics.MetricsCollector;
import com.dtc.core.metrics.MetricsRegistry;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class MetricsModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(MetricsRegistry.class).in(Singleton.class);
        bind(MetricsCollector.class).in(Singleton.class);
    }
}
