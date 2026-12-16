package com.dtc.core.bootstrap.ioc;

import com.dtc.core.metrics.MetricsCollector;
import com.dtc.core.metrics.MetricsRegistry;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;

import io.micrometer.core.instrument.MeterRegistry;

public class MetricsModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(MetricsRegistry.class).in(Singleton.class);
        bind(MetricsCollector.class).in(Singleton.class);
    }

    @Provides
    @Singleton
    public MeterRegistry provideMeterRegistry(MetricsRegistry metricsRegistry) {
        return metricsRegistry.getMeterRegistry();
    }
}
