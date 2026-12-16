package com.dtc.net.cluster.rpc;

import com.dtc.api.rpc.RpcService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 扫描 @RpcService 注解，并将服务注册到 RpcProviderRegistry。
 * <p>由 Guice {@link com.google.inject.spi.InjectionListener} 在注入完成后调用 {@link #registerRpcService(Object)}。</p>
 */
@Singleton
public class RpcServiceBeanPostProcessor {
    
    private final RpcProviderRegistry providerRegistry;
    
    @Inject
    public RpcServiceBeanPostProcessor(RpcProviderRegistry providerRegistry) {
        this.providerRegistry = providerRegistry;
    }

    /**
     * 等价于原 postProcessAfterInitialization：若类型带 {@link RpcService} 则注册到 {@link RpcProviderRegistry}。
     */
    public void registerRpcService(Object bean) {
        Class<?> beanClass = bean.getClass();
        if (beanClass.getName().contains("$$Enhancer") || beanClass.getName().contains("CGLIB")) {
            beanClass = beanClass.getSuperclass();
        }

        RpcService rpcService = beanClass.getAnnotation(RpcService.class);
        if (rpcService != null) {
            String serviceName = rpcService.name();
            if (serviceName == null || serviceName.isEmpty()) {
                if (beanClass.getInterfaces().length > 0) {
                    serviceName = beanClass.getInterfaces()[0].getName();
                } else {
                    serviceName = beanClass.getName();
                }
            }

            providerRegistry.addService(serviceName, bean, rpcService);
        }
    }
}

