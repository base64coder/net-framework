package com.dtc.core.bootstrap.ioc;

import com.dtc.core.serialization.ProtobufSerializer;
import com.google.inject.AbstractModule;
import com.google.inject.Singleton;

public class SerializationModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(ProtobufSerializer.class).in(Singleton.class);
    }
}
