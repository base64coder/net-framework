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
import java.lang.reflect.Method;

import com.google.inject.AbstractModule;
import com.google.inject.Singleton;
import com.google.inject.matcher.AbstractMatcher;
import com.google.inject.matcher.Matcher;
import com.google.inject.matcher.Matchers;

public class PersistenceModule extends AbstractModule {

    /**
     * 方法或声明类上存在注解即匹配；单条 {@code bindInterceptor}，避免类+方法双规则导致拦截器执行两次。
     */
    private static final Matcher<? super Method> DISTRIBUTED_TRANSACTIONAL_METHOD = new AbstractMatcher<Method>() {
        @Override
        public boolean matches(Method method) {
            return method.isAnnotationPresent(DistributedTransactional.class)
                    || method.getDeclaringClass().isAnnotationPresent(DistributedTransactional.class);
        }
    };

    private static final Matcher<? super Method> TRANSACTIONAL_METHOD = new AbstractMatcher<Method>() {
        @Override
        public boolean matches(Method method) {
            return method.isAnnotationPresent(Transactional.class)
                    || method.getDeclaringClass().isAnnotationPresent(Transactional.class);
        }
    };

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

        bindInterceptor(Matchers.any(), DISTRIBUTED_TRANSACTIONAL_METHOD, smartInterceptor);
        bindInterceptor(Matchers.any(), TRANSACTIONAL_METHOD, smartInterceptor);
    }
}
