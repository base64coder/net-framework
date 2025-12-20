package com.dtc.framework.expression.dsl.validation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.annotations.ioc.Service;
import com.dtc.annotations.ioc.Repository;
import com.dtc.framework.beans.annotation.Configuration;

/**
 * 验证上下文构建器
 * 
 * 从编译期环境构建验证上下文
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ValidationContextBuilder {
    
    /**
     * 构建验证上下文
     */
    public static ValidationContext build(ProcessingEnvironment processingEnv, 
                                          javax.annotation.processing.RoundEnvironment roundEnv) {
        return new DefaultValidationContext(processingEnv, roundEnv);
    }
    
    /**
     * 默认验证上下文实现
     */
    private static class DefaultValidationContext implements ValidationContext {
        private final Map<String, VariableInfo> variables = new HashMap<>();
        private final Map<String, FunctionInfo> functions = new HashMap<>();
        private final Map<String, String> beans = new HashMap<>();
        private final Set<String> disabledFeatures = new HashSet<>();
        
        public DefaultValidationContext(ProcessingEnvironment processingEnv,
                                       javax.annotation.processing.RoundEnvironment roundEnv) {
            // 1. 扫描 Bean 定义
            scanBeans(roundEnv);
            
            // 2. 注册内置函数
            registerBuiltinFunctions();
            
            // 3. 设置禁用特性（可根据配置）
            // disabledFeatures.add("reflection");
        }
        
        private void scanBeans(javax.annotation.processing.RoundEnvironment roundEnv) {
            // 扫描 @Component
            for (Element element : roundEnv.getElementsAnnotatedWith(Component.class)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    String beanName = getBeanName(typeElement);
                    beans.put(beanName, typeElement.getQualifiedName().toString());
                }
            }
            
            // 扫描 @Service
            for (Element element : roundEnv.getElementsAnnotatedWith(Service.class)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    String beanName = getBeanName(typeElement);
                    beans.put(beanName, typeElement.getQualifiedName().toString());
                }
            }
            
            // 扫描 @Repository
            for (Element element : roundEnv.getElementsAnnotatedWith(Repository.class)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    String beanName = getBeanName(typeElement);
                    beans.put(beanName, typeElement.getQualifiedName().toString());
                }
            }
            
            // 扫描 @Configuration
            for (Element element : roundEnv.getElementsAnnotatedWith(Configuration.class)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    String beanName = getBeanName(typeElement);
                    beans.put(beanName, typeElement.getQualifiedName().toString());
                }
            }
        }
        
        private String getBeanName(TypeElement typeElement) {
            String simpleName = typeElement.getSimpleName().toString();
            // 首字母小写
            return simpleName.substring(0, 1).toLowerCase() + simpleName.substring(1);
        }
        
        private void registerBuiltinFunctions() {
            // 注册所有内置函数（从 BuiltinFunctions 获取）
            java.util.Map<String, com.dtc.framework.expression.dsl.Function> builtinFunctions = 
                com.dtc.framework.expression.dsl.functions.BuiltinFunctions.getAllFunctions();
            
            for (java.util.Map.Entry<String, com.dtc.framework.expression.dsl.Function> entry : builtinFunctions.entrySet()) {
                String funcName = entry.getKey();
                com.dtc.framework.expression.dsl.Function func = entry.getValue();
                int arity = func.getArity();
                String returnType = func.getReturnType().getName();
                
                // 构建参数类型数组
                // 对于可变参数函数（arity == -1），使用空数组表示
                String[] paramTypes = new String[arity == -1 ? 0 : arity];
                for (int i = 0; i < paramTypes.length; i++) {
                    paramTypes[i] = "Object"; // 参数类型（可以进一步细化）
                }
                
                functions.put(funcName, new FunctionInfo(returnType, paramTypes, false));
            }
        }
        
        @Override
        public Map<String, VariableInfo> getAvailableVariables() {
            return variables;
        }
        
        @Override
        public Map<String, FunctionInfo> getRegisteredFunctions() {
            return functions;
        }
        
        @Override
        public Map<String, String> getBeanDefinitions() {
            return beans;
        }
        
        @Override
        public Set<String> getDisabledFeatures() {
            return disabledFeatures;
        }
        
        @Override
        public boolean hasVariable(String name) {
            return variables.containsKey(name);
        }
        
        @Override
        public boolean hasFunction(String name) {
            return functions.containsKey(name);
        }
        
        @Override
        public boolean hasBean(String name) {
            return beans.containsKey(name);
        }
        
        @Override
        public boolean isFeatureDisabled(String feature) {
            return disabledFeatures.contains(feature);
        }
    }
}
