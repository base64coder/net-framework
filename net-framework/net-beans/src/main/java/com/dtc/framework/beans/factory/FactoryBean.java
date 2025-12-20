package com.dtc.framework.beans.factory;

import com.dtc.framework.beans.exception.BeansException;

/**
 * 工厂 Bean 接口
 * 用于创建复杂的 Bean 实例
 * 
 * 使用方式：
 * <pre class="code">
 * &#064;Component
 * public class MyFactoryBean implements FactoryBean&lt;MyBean&gt; {
 *     &#064;Override
 *     public MyBean getObject() throws Exception {
 *         return new MyBean();
 *     }
 * 
 *     &#064;Override
 *     public Class&lt;?&gt; getObjectType() {
 *         return MyBean.class;
 *     }
 * 
 *     &#064;Override
 *     public boolean isSingleton() {
 *         return true;
 *     }
 * }
 * </pre>
 * 
 * 参考 Spring Framework 的 FactoryBean 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface FactoryBean<T> {
    
    /**
     * 返回此工厂创建的对象的实例
     * 
     * @return 对象实例
     * @throws BeansException 如果创建失败
     */
    T getObject() throws BeansException;
    
    /**
     * 返回此 FactoryBean 创建的对象的类型
     * 
     * @return 对象类型，如果类型未知则返回 null
     */
    Class<?> getObjectType();
    
    /**
     * 返回此 FactoryBean 创建的对象是否是单例
     * 
     * @return 是否是单例
     */
    default boolean isSingleton() {
        return true;
    }
}
