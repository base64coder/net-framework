package com.dtc.core.bootstrap.ioc;

import com.dtc.core.network.netty.codec.CodecFactory;
import com.dtc.core.network.netty.codec.ProtobufDecoder;
import com.dtc.core.network.netty.codec.ProtobufEncoder;
import com.dtc.core.network.netty.codec.SimpleMessageDecoder;
import com.dtc.core.network.netty.codec.SimpleMessageEncoder;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class CodecModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(CodecFactory.class).in(Singleton.class);
        bind(ProtobufDecoder.class).in(Singleton.class);
        bind(ProtobufEncoder.class).in(Singleton.class);
        bind(SimpleMessageDecoder.class).in(Singleton.class);
        bind(SimpleMessageEncoder.class).in(Singleton.class);
    }
}
