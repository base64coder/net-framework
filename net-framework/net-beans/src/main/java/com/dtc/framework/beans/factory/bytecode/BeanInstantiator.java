package com.dtc.framework.beans.factory.bytecode;

/**
 * Bean 实例化器接口
 * 替代 Constructor.newInstance()，使用 ByteBuddy 优化性能
 */
public interface BeanInstantiator {
    /**
     * 创建无参构造器实例
     */
    Object newInstance();
    
    /**
     * 创建有参构造器实例
     * 
     * @param args 构造器参数
     * @return 实例
     */
    default Object newInstance(Object... args) {
        throw new UnsupportedOperationException("This instantiator does not support parameterized constructors");
    }
}

