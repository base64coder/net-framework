package com.dtc.framework.beans.factory.support;

import com.dtc.framework.beans.factory.BeanFactory;

/**
 * 占位接口：自动配置选择器在存在该能力时使用更精细的 Bean 定义查询。
 */
public interface DefaultListableBeanFactory extends BeanFactory {

    Object getBeanDefinition(String beanName);
}
