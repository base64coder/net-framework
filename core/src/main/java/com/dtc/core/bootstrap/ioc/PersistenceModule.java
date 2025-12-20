package com.dtc.core.bootstrap.ioc;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.annotations.transaction.Transactional;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.DataStore;
import com.dtc.core.persistence.PersistenceManager;
import com.dtc.core.persistence.impl.DataSourceInitializer;
import com.dtc.core.persistence.impl.DynamicDataSourceProvider;
import com.dtc.core.persistence.transaction.distributed.GlobalTransactionManager;
import com.dtc.core.persistence.transaction.distributed.impl.DbBasedGlobalTransactionManager;
import com.dtc.framework.beans.module.AbstractModule;
import com.dtc.framework.beans.module.matcher.Matchers;

/**
 * 持久化模块
 * 配置持久化相关的依赖注入
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class PersistenceModule extends AbstractModule {

    @Override
    protected void configure() {
        // 绑定数据源提供者
        // 只绑定接口到实现类，避免多Bean冲突
        // 如果其他地方需要直接注入 DynamicDataSourceProvider，应该使用 DataSourceProvider 接口
        bind(DataSourceProvider.class).to(DynamicDataSourceProvider.class).asEagerSingleton();
        
        // 注意：不要重复绑定 DynamicDataSourceProvider.class，这会导致多Bean冲突
        // 如果 DataSourceInitializer 需要 DynamicDataSourceProvider，应该修改为使用 DataSourceProvider 接口
        // 或者使用 @Named 注解来区分

        // 绑定数据源初始化器（必须在 DynamicDataSourceProvider 之后绑定）
        bind(DataSourceInitializer.class).asEagerSingleton();

        // 绑定持久化管理器
        bind(PersistenceManager.class).asEagerSingleton();

        // 绑定数据存储
        bind(DataStore.class).asEagerSingleton();
        
        // 绑定全局事务管理器
        bind(GlobalTransactionManager.class).to(DbBasedGlobalTransactionManager.class).asEagerSingleton();

        // 配置智能事务拦截器（混合模式）
        // 统一处理 @Transactional 和 @DistributedTransactional
        com.dtc.core.persistence.transaction.SmartTransactionInterceptor smartInterceptor = 
                new com.dtc.core.persistence.transaction.SmartTransactionInterceptor();
        requestInjection(smartInterceptor);
        
        // 绑定 @DistributedTransactional 拦截器
        bindInterceptor(Matchers.annotatedWith(DistributedTransactional.class), Matchers.any(), smartInterceptor);
        bindInterceptor(Matchers.any(), Matchers.annotatedWith(DistributedTransactional.class), smartInterceptor);
        
        // 绑定 @Transactional 拦截器
        bindInterceptor(Matchers.annotatedWith(Transactional.class), Matchers.any(), smartInterceptor);
        bindInterceptor(Matchers.any(), Matchers.annotatedWith(Transactional.class), smartInterceptor);
        
        // 保留原有的拦截器作为备用（向后兼容）
        // 如果需要，可以保留原有的 TransactionInterceptor 和 DistributedTransactionInterceptor
    }
}
