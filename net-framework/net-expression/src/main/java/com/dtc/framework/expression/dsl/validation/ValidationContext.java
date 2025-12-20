package com.dtc.framework.expression.dsl.validation;

import java.util.Map;
import java.util.Set;

/**
 * 验证上下文
 * 
 * 提供验证时需要的上下文信息：
 * - 可用变量及其类型
 * - 注册的函数
 * - Bean 定义
 * - 禁用特性列表
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface ValidationContext {
    
    /**
     * 获取可用变量及其类型
     * 
     * @return 变量名到类型的映射
     */
    Map<String, VariableInfo> getAvailableVariables();
    
    /**
     * 获取注册的函数
     * 
     * @return 函数名到函数信息的映射
     */
    Map<String, FunctionInfo> getRegisteredFunctions();
    
    /**
     * 获取 Bean 定义
     * 
     * @return Bean 名到 Bean 类型的映射
     */
    Map<String, String> getBeanDefinitions();
    
    /**
     * 获取禁用特性列表
     * 
     * @return 禁用的特性集合
     */
    Set<String> getDisabledFeatures();
    
    /**
     * 检查变量是否存在
     */
    boolean hasVariable(String name);
    
    /**
     * 检查函数是否注册
     */
    boolean hasFunction(String name);
    
    /**
     * 检查 Bean 是否存在
     */
    boolean hasBean(String name);
    
    /**
     * 检查特性是否被禁用
     */
    boolean isFeatureDisabled(String feature);
    
    /**
     * 变量信息
     */
    class VariableInfo {
        private final String typeName;
        private final boolean nullable;
        
        public VariableInfo(String typeName, boolean nullable) {
            this.typeName = typeName;
            this.nullable = nullable;
        }
        
        public String getTypeName() {
            return typeName;
        }
        
        public boolean isNullable() {
            return nullable;
        }
    }
    
    /**
     * 函数信息
     */
    class FunctionInfo {
        private final String returnType;
        private final String[] parameterTypes;
        private final boolean nullable;
        
        public FunctionInfo(String returnType, String[] parameterTypes, boolean nullable) {
            this.returnType = returnType;
            this.parameterTypes = parameterTypes;
            this.nullable = nullable;
        }
        
        public String getReturnType() {
            return returnType;
        }
        
        public String[] getParameterTypes() {
            return parameterTypes;
        }
        
        public boolean isNullable() {
            return nullable;
        }
    }
}
