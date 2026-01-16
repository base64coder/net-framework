package com.dtc.framework.aot.processor;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import com.dtc.annotations.transaction.DistributedTransactional;
import com.dtc.annotations.transaction.Transactional;
import com.google.auto.service.AutoService;

/**
 * AOP 代理类编译期生成处理器
 * 
 * 在编译期扫描需要代理的类，生成代理类源码
 * 特点：无反射、无 CGLIB、无 JDK Proxy，运行时直接使用生成的类
 * 
 * @author Jun Liu
 * @date 2025.12.15
 */
@AutoService(Processor.class)
@SupportedAnnotationTypes({
    "com.dtc.annotations.transaction.Transactional",
    "com.dtc.annotations.transaction.DistributedTransactional",
    "com.dtc.framework.aop.annotation.Aspect"
})
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public class AopProxyProcessor extends AbstractProcessor {
    
    private static final String PROXY_SUFFIX = "$Proxy";
    
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            return false;
        }
        
        try {
            // 1. 扫描需要代理的类
            Set<TypeElement> proxyTargets = findProxyTargets(roundEnv);
            
            // 2. 为每个目标类生成代理类
            for (TypeElement target : proxyTargets) {
                generateProxyClass(target, roundEnv);
            }
            
            return true;
        } catch (Exception e) {
            processingEnv.getMessager().printMessage(
                Diagnostic.Kind.ERROR,
                "Failed to generate AOP proxy classes: " + e.getMessage()
            );
            return false;
        }
    }
    
    /**
     * 查找需要代理的目标类
     */
    private Set<TypeElement> findProxyTargets(RoundEnvironment roundEnv) {
        Set<TypeElement> targets = new HashSet<>();
        
        // 查找带有 @Transactional 注解的类和方法
        for (Element element : roundEnv.getElementsAnnotatedWith(Transactional.class)) {
            if (element.getKind() == ElementKind.CLASS) {
                targets.add((TypeElement) element);
            } else if (element.getKind() == ElementKind.METHOD) {
                TypeElement enclosingClass = (TypeElement) element.getEnclosingElement();
                targets.add(enclosingClass);
            }
        }
        
        // 查找带有 @DistributedTransactional 注解的类和方法
        for (Element element : roundEnv.getElementsAnnotatedWith(DistributedTransactional.class)) {
            if (element.getKind() == ElementKind.CLASS) {
                targets.add((TypeElement) element);
            } else if (element.getKind() == ElementKind.METHOD) {
                TypeElement enclosingClass = (TypeElement) element.getEnclosingElement();
                targets.add(enclosingClass);
            }
        }
        
        return targets;
    }
    
    /**
     * 生成代理类
     */
    private void generateProxyClass(TypeElement target, RoundEnvironment roundEnv) throws IOException {
        String packageName = getPackageName(target);
        String simpleClassName = target.getSimpleName().toString();
        String proxyClassName = simpleClassName + PROXY_SUFFIX;
        String fullProxyClassName = packageName.isEmpty() ? proxyClassName : packageName + "." + proxyClassName;
        
        JavaFileObject file = processingEnv.getFiler().createSourceFile(fullProxyClassName, target);
        
        try (Writer writer = file.openWriter()) {
            generateProxyCode(writer, target, packageName, simpleClassName, proxyClassName, roundEnv);
        }
    }
    
    /**
     * 生成代理类源码
     */
    private void generateProxyCode(Writer writer, TypeElement target, 
                                   String packageName, String simpleClassName, 
                                   String proxyClassName, RoundEnvironment roundEnv) throws IOException {
        // 1. 生成包声明
        if (!packageName.isEmpty()) {
            writer.write("package " + packageName + ";\n\n");
        }
        
        // 2. 生成导入
        writer.write("import com.dtc.framework.aop.framework.InterceptorRegistry;\n");
        writer.write("import com.dtc.framework.aop.framework.DirectMethodInvocation;\n");
        writer.write("import com.dtc.framework.aop.MethodInterceptor;\n");
        writer.write("import java.lang.reflect.Method;\n");
        writer.write("import java.util.List;\n\n");
        
        // 3. 生成类声明
        writer.write("/**\n");
        writer.write(" * 编译期生成的 AOP 代理类\n");
        writer.write(" * 目标类: " + target.getQualifiedName() + "\n");
        writer.write(" * 生成时间: " + new java.util.Date() + "\n");
        writer.write(" */\n");
        writer.write("public class " + proxyClassName + " extends " + simpleClassName + " {\n\n");
        
        // 4. 生成字段
        writer.write("    private final " + simpleClassName + " target;\n");
        writer.write("    private final com.dtc.framework.aop.framework.InterceptorRegistry registry;\n\n");
        
        // 5. 生成构造函数
        writer.write("    public " + proxyClassName + "(" + simpleClassName + " target, com.dtc.framework.aop.framework.InterceptorRegistry registry) {\n");
        writer.write("        super();\n");
        writer.write("        this.target = target;\n");
        writer.write("        this.registry = registry;\n");
        writer.write("    }\n\n");
        
        // 6. 为每个需要拦截的方法生成代理方法
        List<ExecutableElement> interceptableMethods = getInterceptableMethods(target, roundEnv);
        for (ExecutableElement method : interceptableMethods) {
            generateProxyMethod(writer, method, simpleClassName);
        }
        
        // 7. 生成辅助方法
        if (!interceptableMethods.isEmpty()) {
            generateHelperMethods(writer, simpleClassName);
        }
        
        writer.write("}\n");
    }
    
    /**
     * 获取需要拦截的方法
     */
    private List<ExecutableElement> getInterceptableMethods(TypeElement target, RoundEnvironment roundEnv) {
        List<ExecutableElement> methods = new ArrayList<>();
        
        for (Element element : target.getEnclosedElements()) {
            if (element.getKind() == ElementKind.METHOD) {
                ExecutableElement method = (ExecutableElement) element;
                
                // 检查方法是否有事务注解
                if (method.getAnnotation(Transactional.class) != null ||
                    method.getAnnotation(DistributedTransactional.class) != null ||
                    target.getAnnotation(Transactional.class) != null ||
                    target.getAnnotation(DistributedTransactional.class) != null) {
                    
                    // 跳过 Object 类的方法
                    if (!method.getSimpleName().toString().equals("equals") &&
                        !method.getSimpleName().toString().equals("hashCode") &&
                        !method.getSimpleName().toString().equals("toString") &&
                        !method.getSimpleName().toString().equals("clone") &&
                        !method.getSimpleName().toString().equals("finalize")) {
                        methods.add(method);
                    }
                }
            }
        }
        
        return methods;
    }
    
    /**
     * 生成代理方法
     */
    private void generateProxyMethod(Writer writer, ExecutableElement method, String simpleClassName) throws IOException {
        String methodName = method.getSimpleName().toString();
        String returnType = method.getReturnType().toString();
        boolean isVoid = returnType.equals("void");
        
        // 生成方法签名
        writer.write("    @Override\n");
        writer.write("    public " + returnType + " " + methodName + "(");
        
        // 生成参数
        List<? extends VariableElement> parameters = method.getParameters();
        List<String> paramNames = new ArrayList<>();
        for (int i = 0; i < parameters.size(); i++) {
            VariableElement param = parameters.get(i);
            String paramType = param.asType().toString();
            String paramName = param.getSimpleName().toString();
            paramNames.add(paramName);
            
            if (i > 0) {
                writer.write(", ");
            }
            writer.write(paramType + " " + paramName);
        }
        writer.write(")");
        
        // 生成异常声明
        List<? extends TypeMirror> exceptions = method.getThrownTypes();
        if (!exceptions.isEmpty()) {
            writer.write(" throws ");
            for (int i = 0; i < exceptions.size(); i++) {
                if (i > 0) {
                    writer.write(", ");
                }
                writer.write(exceptions.get(i).toString());
            }
        }
        
        writer.write(" {\n");
        
        // 生成方法体：使用拦截器链
        // 生成完全无反射的代理方法
        // 优化：不使用 Method 对象，直接调用目标方法
        
        // 生成完全无反射的代理方法
        // 优化策略：
        // 1. 方法调用直接使用 target.method()，不使用反射
        // 2. Method 对象仅用于查找拦截器（这是必要的）
        // 3. 拦截器链执行时，最终调用也是无反射的
        
        // 生成参数数组
        writer.write("        Object[] args = new Object[]{");
        for (int i = 0; i < paramNames.size(); i++) {
            if (i > 0) {
                writer.write(", ");
            }
            writer.write(paramNames.get(i));
        }
        writer.write("};\n");
        
        // 获取 Method 对象（仅用于查找拦截器）
        writer.write("        java.lang.reflect.Method method = getMethod(\"" + methodName + "\"");
        if (!parameters.isEmpty()) {
            writer.write(", new Class<?>[]{");
            for (int i = 0; i < parameters.size(); i++) {
                if (i > 0) {
                    writer.write(", ");
                }
                VariableElement param = parameters.get(i);
                String paramType = getTypeString(param.asType());
                writer.write(paramType + ".class");
            }
            writer.write("}");
        } else {
            writer.write(", new Class<?>[0]");
        }
        writer.write(");\n");
        
        // 创建直接调用器（无反射）
        writer.write("        java.util.function.Function<Object[], Object> directInvoker = (args) -> {\n");
        writer.write("            try {\n");
        if (isVoid) {
            writer.write("                target." + methodName + "(");
            for (int i = 0; i < paramNames.size(); i++) {
                if (i > 0) {
                    writer.write(", ");
                }
                VariableElement param = parameters.get(i);
                String paramType = getTypeString(param.asType());
                writer.write("(" + paramType + ") args[" + i + "]");
            }
            writer.write(");\n");
            writer.write("                return null;\n");
        } else {
            writer.write("                return target." + methodName + "(");
            for (int i = 0; i < paramNames.size(); i++) {
                if (i > 0) {
                    writer.write(", ");
                }
                VariableElement param = parameters.get(i);
                String paramType = getTypeString(param.asType());
                writer.write("(" + paramType + ") args[" + i + "]");
            }
            writer.write(");\n");
        }
        writer.write("            } catch (Throwable e) {\n");
        writer.write("                throw new RuntimeException(e);\n");
        writer.write("            }\n");
        writer.write("        };\n");
        
        // 查找拦截器
        writer.write("        \n");
        writer.write("        java.util.List<com.dtc.framework.aop.MethodInterceptor> interceptors = \n");
        writer.write("            registry.findInterceptors(" + simpleClassName + ".class, method);\n");
        writer.write("        \n");
        writer.write("        // 如果没有拦截器，直接调用目标方法（完全无反射）\n");
        writer.write("        if (interceptors.isEmpty()) {\n");
        if (isVoid) {
            writer.write("            target." + methodName + "(");
        } else {
            writer.write("            return target." + methodName + "(");
        }
        for (int i = 0; i < paramNames.size(); i++) {
            if (i > 0) {
                writer.write(", ");
            }
            writer.write(paramNames.get(i));
        }
        writer.write(");\n");
        if (!isVoid) {
            writer.write("            return null; // 不会执行到这里\n");
        }
        writer.write("        }\n");
        writer.write("        \n");
        writer.write("        // 创建直接方法调用并执行拦截器链（最终调用无反射）\n");
        writer.write("        com.dtc.framework.aop.framework.DirectMethodInvocation invocation = \n");
        writer.write("            new com.dtc.framework.aop.framework.DirectMethodInvocation(\n");
        writer.write("                target, method, args, directInvoker, interceptors, 0);\n");
        if (isVoid) {
            writer.write("        invocation.proceed();\n");
        } else {
            writer.write("        return (" + returnType + ") invocation.proceed();\n");
        }
        
        writer.write("    }\n\n");
    }
    
    /**
     * 生成辅助方法：获取 Method 对象（用于运行时查找拦截器）
     * 虽然仍然使用反射获取 Method，但这是必要的，因为需要在运行时查找拦截器
     * 实际的方法调用是无反射的（直接调用 target.method()）
     */
    private void generateHelperMethods(Writer writer, String simpleClassName) throws IOException {
        writer.write("    /**\n");
        writer.write("     * 获取方法对象（用于运行时查找拦截器）\n");
        writer.write("     * 注意：虽然使用了反射，但这是必要的，用于查找匹配的拦截器\n");
        writer.write("     * 实际的方法调用是无反射的（直接调用 target.method()）\n");
        writer.write("     */\n");
        writer.write("    private static java.lang.reflect.Method getMethod(String methodName, Class<?>... paramTypes) {\n");
        writer.write("        try {\n");
        writer.write("            return " + simpleClassName + ".class.getMethod(methodName, paramTypes);\n");
        writer.write("        } catch (NoSuchMethodException e) {\n");
        writer.write("            throw new RuntimeException(\"Method not found: \" + methodName, e);\n");
        writer.write("        }\n");
        writer.write("    }\n\n");
    }
    
    /**
     * 获取类型字符串（处理泛型、数组等）
     */
    private String getTypeString(TypeMirror type) {
        String typeStr = type.toString();
        // 处理泛型类型，提取原始类型
        if (typeStr.contains("<")) {
            typeStr = typeStr.substring(0, typeStr.indexOf("<"));
        }
        return typeStr;
    }
    
    /**
     * 获取包名
     */
    private String getPackageName(TypeElement typeElement) {
        Element enclosing = typeElement.getEnclosingElement();
        while (enclosing != null && enclosing.getKind() != ElementKind.PACKAGE) {
            enclosing = enclosing.getEnclosingElement();
        }
        if (enclosing != null) {
            return ((PackageElement) enclosing).getQualifiedName().toString();
        }
        return "";
    }
}
