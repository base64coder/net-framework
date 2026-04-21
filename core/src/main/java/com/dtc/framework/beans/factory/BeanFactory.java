package com.dtc.framework.beans.factory;

/**
 * 最小 BeanFactory 抽象（供条件装配等沿用旧包名）。
 */
public interface BeanFactory {

    <T> T getBean(Class<T> requiredType);
}
