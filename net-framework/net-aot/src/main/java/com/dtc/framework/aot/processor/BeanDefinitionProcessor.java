package com.dtc.framework.aot.processor;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.annotations.ioc.Service;
import com.dtc.annotations.ioc.Repository;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.Value;
import com.google.auto.service.AutoService;

import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.*;

/**
 * Bean 定义 AOT 处理器
 * 在编译时生成 Bean 定义元数据，减少运行时扫描开销
 * 
 * 功能：
 * 1. 扫描所有 Bean 类
 * 2. 分析依赖注入点（构造器、字段、方法）
 * 3. 生成 Bean 定义元数据
 * 4. 生成 Bean 注册配置
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@AutoService(Processor.class)
@SupportedAnnotationTypes({
    "com.dtc.framework.beans.annotation.Component",
    "com.dtc.framework.beans.annotation.Service",
    "com.dtc.framework.beans.annotation.Repository",
    "com.dtc.framework.beans.annotation.Configuration"
})
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public class BeanDefinitionProcessor extends AbstractProcessor {

    private final Map<String, BeanDefinitionMetadata> beanDefinitions = new HashMap<>();

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            generateBeanDefinitions();
            return false;
        }

        for (TypeElement annotation : annotations) {
            for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    processBeanClass(typeElement);
                }
            }
        }
        return false;
    }

    private void processBeanClass(TypeElement typeElement) {
        String className = typeElement.getQualifiedName().toString();
        
        BeanDefinitionMetadata metadata = new BeanDefinitionMetadata();
        metadata.className = className;
        metadata.scope = determineScope(typeElement);
        metadata.isLazy = hasLazyAnnotation(typeElement);

        // 分析构造器注入
        for (Element enclosed : typeElement.getEnclosedElements()) {
            if (enclosed.getKind() == ElementKind.CONSTRUCTOR) {
                ExecutableElement constructor = (ExecutableElement) enclosed;
                if (hasInjectAnnotation(constructor)) {
                    metadata.constructorInjection = collectConstructorDependencies(constructor);
                    break;
                }
            }
        }

        // 分析字段注入
        for (Element enclosed : typeElement.getEnclosedElements()) {
            if (enclosed.getKind() == ElementKind.FIELD) {
                VariableElement field = (VariableElement) enclosed;
                if (hasInjectAnnotation(field) || hasValueAnnotation(field)) {
                    metadata.fieldInjections.add(collectFieldDependency(field));
                }
            }
        }

        // 分析方法注入
        for (Element enclosed : typeElement.getEnclosedElements()) {
            if (enclosed.getKind() == ElementKind.METHOD) {
                ExecutableElement method = (ExecutableElement) enclosed;
                if (hasInjectAnnotation(method)) {
                    metadata.methodInjections.add(collectMethodDependency(method));
                }
            }
        }

        beanDefinitions.put(className, metadata);
    }

    private String determineScope(TypeElement typeElement) {
        // 检查 @Singleton 或其他作用域注解
        for (AnnotationMirror annotation : typeElement.getAnnotationMirrors()) {
            String annotationName = annotation.getAnnotationType().toString();
            if (annotationName.contains("Singleton")) {
                return "singleton";
            }
        }
        return "prototype"; // 默认
    }

    private boolean hasLazyAnnotation(TypeElement typeElement) {
        for (AnnotationMirror annotation : typeElement.getAnnotationMirrors()) {
            if (annotation.getAnnotationType().toString().contains("Lazy")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasInjectAnnotation(Element element) {
        for (AnnotationMirror annotation : element.getAnnotationMirrors()) {
            String annotationName = annotation.getAnnotationType().toString();
            if (annotationName.contains("Inject") || annotationName.contains("Autowired")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasValueAnnotation(Element element) {
        for (AnnotationMirror annotation : element.getAnnotationMirrors()) {
            if (annotation.getAnnotationType().toString().contains("Value")) {
                return true;
            }
        }
        return false;
    }

    private List<String> collectConstructorDependencies(ExecutableElement constructor) {
        List<String> dependencies = new ArrayList<>();
        for (VariableElement param : constructor.getParameters()) {
            dependencies.add(param.asType().toString());
        }
        return dependencies;
    }

    private FieldDependency collectFieldDependency(VariableElement field) {
        FieldDependency dep = new FieldDependency();
        dep.fieldName = field.getSimpleName().toString();
        dep.fieldType = field.asType().toString();
        dep.hasValue = hasValueAnnotation(field);
        return dep;
    }

    private MethodDependency collectMethodDependency(ExecutableElement method) {
        MethodDependency dep = new MethodDependency();
        dep.methodName = method.getSimpleName().toString();
        dep.parameterTypes = new ArrayList<>();
        for (VariableElement param : method.getParameters()) {
            dep.parameterTypes.add(param.asType().toString());
        }
        return dep;
    }

    private void generateBeanDefinitions() {
        try {
            FileObject resource = processingEnv.getFiler().createResource(
                StandardLocation.CLASS_OUTPUT, "", "META-INF/dtc-bean-definitions.index"
            );
            
            try (Writer writer = new BufferedWriter(new OutputStreamWriter(resource.openOutputStream()))) {
                for (BeanDefinitionMetadata metadata : beanDefinitions.values()) {
                    writer.write(metadata.className);
                    writer.write("|");
                    writer.write(metadata.scope);
                    writer.write("|");
                    writer.write(metadata.isLazy ? "1" : "0");
                    writer.write("|");
                    writer.write(metadata.constructorInjection != null ? String.join(",", metadata.constructorInjection) : "");
                    writer.write("|");
                    writer.write(String.valueOf(metadata.fieldInjections.size()));
                    writer.write("|");
                    writer.write(String.valueOf(metadata.methodInjections.size()));
                    writer.write("\n");
                }
            }
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(
                Diagnostic.Kind.ERROR,
                "Failed to generate bean definitions: " + e.getMessage()
            );
        }
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    // 内部类：Bean 定义元数据
    static class BeanDefinitionMetadata {
        String className;
        String scope;
        boolean isLazy;
        List<String> constructorInjection;
        List<FieldDependency> fieldInjections = new ArrayList<>();
        List<MethodDependency> methodInjections = new ArrayList<>();
    }

    static class FieldDependency {
        String fieldName;
        String fieldType;
        boolean hasValue;
    }

    static class MethodDependency {
        String methodName;
        List<String> parameterTypes;
    }
}

