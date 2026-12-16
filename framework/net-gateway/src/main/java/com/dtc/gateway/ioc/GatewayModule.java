package com.dtc.gateway.ioc;

import com.dtc.annotations.protocol.GameHandler;
import com.dtc.api.spi.GatewayBinaryDispatcher;
import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.core.bootstrap.config.ConfigurationService;
import com.dtc.core.bootstrap.launcher.StartupHook;
import com.dtc.gateway.abac.GatewayOpcodeAuthorizer;
import com.dtc.gateway.abac.GatewayPolicySnapshotSyncer;
import com.dtc.gateway.abac.SafeAbacConditionEvaluator;
import com.dtc.gateway.auth.GatewaySecurityConfig;
import com.dtc.gateway.auth.OidcJwtVerifier;
import com.dtc.gateway.broadcast.ZeroCopyBroadcaster;
import com.dtc.gateway.lifecycle.GatewayGracefulShutdownManager;
import com.dtc.gateway.protocol.PayloadCompressor;
import com.dtc.gateway.proxy.GatewayBackendProxy;
import com.dtc.gateway.proxy.GatewayDispatcherImpl;
import com.dtc.gateway.router.OpcodeRouter;
import com.dtc.gateway.session.GameSessionRegistry;
import com.dtc.gateway.session.InMemorySessionDirectory;
import com.dtc.gateway.session.RedisSessionDirectory;
import com.dtc.gateway.session.SessionDirectory;
import com.dtc.net.cluster.rpc.stream.DownstreamEnvelopeHandler;
import com.google.inject.AbstractModule;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.Provides;
import com.google.inject.multibindings.Multibinder;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@code net-gateway} Guice 依赖注入模块（热路径零 AOP 代理）。
 * <ul>
 *   <li>默认绑定 {@link InMemorySessionDirectory}，配置了 {@code dtc.redis.uri} 时自动切换 {@link RedisSessionDirectory}；</li>
 *   <li>将 {@link OidcJwtVerifier} 绑定至 {@link GatewayTokenVerifier}；</li>
 *   <li>将 {@link GatewayDispatcherImpl} 绑定至 {@link GatewayBinaryDispatcher} 与 {@link DownstreamEnvelopeHandler}。</li>
 * </ul>
 */
public class GatewayModule extends AbstractModule {

    private final GatewaySecurityConfig explicitConfig;

    public GatewayModule() {
        this(null);
    }

    public GatewayModule(GatewaySecurityConfig explicitConfig) {
        this.explicitConfig = explicitConfig;
    }

    @Override
    protected void configure() {
        bind(SafeAbacConditionEvaluator.class).in(Singleton.class);
        bind(GatewayOpcodeAuthorizer.class).in(Singleton.class);
        bind(GatewayPolicySnapshotSyncer.class).in(Singleton.class);
        bind(OidcJwtVerifier.class).in(Singleton.class);
        bind(GatewayTokenVerifier.class).to(OidcJwtVerifier.class);

        bind(OpcodeRouter.class).in(Singleton.class);
        bind(ZeroCopyBroadcaster.class).in(Singleton.class);
        bind(GameSessionRegistry.class).in(Singleton.class);
        bind(GatewayBackendProxy.class).in(Singleton.class);
        bind(GatewayGracefulShutdownManager.class).in(Singleton.class);

        bind(GatewayDispatcherImpl.class).in(Singleton.class);
        bind(GatewayBinaryDispatcher.class).to(GatewayDispatcherImpl.class);
        bind(DownstreamEnvelopeHandler.class).to(GatewayDispatcherImpl.class);

        bind(GatewayStartupHook.class).in(Singleton.class);
        Multibinder.newSetBinder(binder(), StartupHook.class).addBinding().to(GatewayStartupHook.class);
    }

    @Provides
    @Singleton
    GatewaySecurityConfig provideGatewaySecurityConfig(Injector injector) {
        if (explicitConfig != null) {
            return explicitConfig;
        }
        if (injector.getExistingBinding(Key.get(ConfigurationService.class)) != null) {
            return new GatewaySecurityConfig(injector.getInstance(ConfigurationService.class));
        }
        return new GatewaySecurityConfig();
    }

    @Provides
    @Singleton
    PayloadCompressor providePayloadCompressor(GatewaySecurityConfig config) {
        return new PayloadCompressor(config.getMaxUncompressedSize());
    }

    @Provides
    @Singleton
    SessionDirectory provideSessionDirectory(GatewaySecurityConfig config) {
        String redisUri = config.getRedisUri();
        if (redisUri != null && !redisUri.isBlank()) {
            return new RedisSessionDirectory(config);
        }
        return new InMemorySessionDirectory();
    }

    /**
     * 网关启动与停服生命周期钩子：
     * 自动启动 {@link GatewayPolicySnapshotSyncer} 并从 Guice 容器自动扫描注册全部 {@link GameHandler} Bean。
     */
    @Singleton
    public static final class GatewayStartupHook implements StartupHook {

        private final Injector injector;
        private final GatewaySecurityConfig config;
        private final GatewayPolicySnapshotSyncer abacSyncer;
        private final OpcodeRouter opcodeRouter;
        private final GatewayGracefulShutdownManager shutdownManager;
        private final AtomicBoolean started = new AtomicBoolean(false);

        @Inject
        public GatewayStartupHook(
                Injector injector,
                GatewaySecurityConfig config,
                GatewayPolicySnapshotSyncer abacSyncer,
                OpcodeRouter opcodeRouter,
                GatewayGracefulShutdownManager shutdownManager) {
            this.injector = injector;
            this.config = config;
            this.abacSyncer = abacSyncer;
            this.opcodeRouter = opcodeRouter;
            this.shutdownManager = shutdownManager;
        }

        @Override
        public void onServerStartup() {
            if (!started.compareAndSet(false, true)) {
                return;
            }
            if (config.isAbacEnabled()) {
                abacSyncer.start();
            }
            for (Key<?> key : injector.getAllBindings().keySet()) {
                Class<?> rawType = key.getTypeLiteral().getRawType();
                if (Provider.class.equals(rawType)) {
                    continue;
                }
                if (rawType.isAnnotationPresent(GameHandler.class)) {
                    Object handlerBean = injector.getInstance(key);
                    opcodeRouter.registerAnnotatedBean(handlerBean);
                }
            }
        }

        @Override
        public void onServerShutdown() {
            shutdownManager.initiateGracefulShutdown("SERVER_STOPPING");
        }
    }
}
