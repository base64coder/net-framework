package com.dtc.core.bootstrap.ioc;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.annotations.transaction.Transactional;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.DataStore;
import com.dtc.core.persistence.PersistenceManager;
import com.dtc.core.persistence.impl.DataSourceInitializer;
import com.dtc.core.persistence.impl.DynamicDataSourceProvider;
import com.dtc.core.persistence.transaction.SmartTransactionInterceptor;
import com.dtc.core.persistence.transaction.distributed.BranchTransactionCoordinator;
import com.dtc.core.persistence.transaction.distributed.GlobalTransactionManager;
import com.dtc.core.persistence.transaction.distributed.impl.DbBasedGlobalTransactionManager;
import com.dtc.core.persistence.transaction.distributed.impl.LocalBranchTransactionCoordinator;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.matcher.Matchers;

public class PersistenceModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(DataSourceProvider.class).to(DynamicDataSourceProvider.class).in(Singleton.class);
        bind(DataSourceInitializer.class).in(Singleton.class);
        bind(PersistenceManager.class).in(Singleton.class);
        bind(DataStore.class).in(Singleton.class);
        bind(GlobalTransactionManager.class).to(DbBasedGlobalTransactionManager.class).in(Singleton.class);
        bind(BranchTransactionCoordinator.class).to(LocalBranchTransactionCoordinator.class).in(Singleton.class);

        SmartTransactionInterceptor smartInterceptor = new SmartTransactionInterceptor();
        requestInjection(smartInterceptor);

        bindInterceptor(Matchers.annotatedWith(DistributedTransactional.class), Matchers.any(), smartInterceptor);
        bindInterceptor(Matchers.any(), Matchers.annotatedWith(DistributedTransactional.class), smartInterceptor);
        bindInterceptor(Matchers.annotatedWith(Transactional.class), Matchers.any(), smartInterceptor);
        bindInterceptor(Matchers.any(), Matchers.annotatedWith(Transactional.class), smartInterceptor);
    }
}
