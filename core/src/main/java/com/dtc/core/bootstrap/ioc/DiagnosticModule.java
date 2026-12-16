package com.dtc.core.bootstrap.ioc;

import com.dtc.core.diagnostic.DiagnosticService;
import com.dtc.core.diagnostic.HealthChecker;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class DiagnosticModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(DiagnosticService.class).in(Singleton.class);
        bind(HealthChecker.class).in(Singleton.class);
    }
}
