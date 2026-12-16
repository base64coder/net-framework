package com.dtc.core.bootstrap.ioc;

import com.google.inject.AbstractModule;

/**
 * @deprecated 已由协议无关的 {@link ProtocolMessagingModule} 取代；保留委派以兼容外部手动实例化。
 */
@Deprecated
public class WebModule extends AbstractModule {

    @Override
    protected void configure() {
        install(new ProtocolMessagingModule());
    }
}
