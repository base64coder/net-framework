package com.dtc.core.bootstrap.ioc;

import com.dtc.core.security.AuthenticationService;
import com.dtc.core.security.AuthorizationService;
import com.dtc.core.security.SecurityManager;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class SecurityModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(SecurityManager.class).in(Singleton.class);
        bind(AuthenticationService.class).in(Singleton.class);
        bind(AuthorizationService.class).in(Singleton.class);
    }
}
