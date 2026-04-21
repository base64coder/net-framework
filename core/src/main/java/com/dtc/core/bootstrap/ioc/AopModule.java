package com.dtc.core.bootstrap.ioc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.inject.AbstractModule;

/**
 * 原自研 AOP 装配入口；框架 AOP 模块已移除，此处保留空模块以维持模块列表稳定。
 */
public class AopModule extends AbstractModule {

    private static final Logger log = LoggerFactory.getLogger(AopModule.class);

    @Override
    protected void configure() {
        log.debug("AopModule: legacy AOP stack removed; no bindings.");
    }
}
