package com.dtc.framework.aot.processor;

import com.dtc.framework.beans.annotation.Component;
import com.dtc.annotations.ioc.Service;
import com.dtc.annotations.ioc.Repository;
import com.dtc.framework.beans.annotation.Configuration;
import com.google.auto.service.AutoService;

import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.*;

/**
 * 反射访问器 AOT 处理器
 * 在编译时生成反射访问器类，替代运行时的 ByteBuddy 生成
 * 
 * 功能：
 * 1. 扫描所有 @Component、@Service、@Repository、@Configuration 类
 * 2. 分析类的构造器、字段、方法
 * 3. 生成 BeanInstantiator、FieldAccessor、MethodInvoker 类
 * 4. 生成反射元数据索引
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
public class ReflectionAccessorProcessor extends AbstractProcessor {

    private final Map<String, ClassMetadata> classMetadataMap = new HashMap<>();
    private final Set<String> processedClasses = new HashSet<>();

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            generateReflectionAccessors();
            generateMetadataIndex();
            return false;
        }

        // 收集所有需要处理的类
        for (TypeElement annotation : annotations) {
            for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
                if (element instanceof TypeElement) {
                    TypeElement typeElement = (TypeElement) element;
                    processClass(typeElement);
                }
            }
        }
        return false;
    }

    /**
     * 处理类，收集元数据
     */
    private void processClass(TypeElement typeElement) {
        String className = typeElement.getQualifiedName().toString();
        if (processedClasses.contains(className)) {
            return;
        }
        processedClasses.add(className);

        ClassMetadata metadata = new ClassMetadata();
        metadata.className = className;
        metadata.simpleName = typeElement.getSimpleName().toString();

        // 收集构造器
        for (Element enclosed : typeElement.getEnclosedElements()) {
            if (enclosed.getKind() == ElementKind.CONSTRUCTOR) {
                ExecutableElement constructor = (ExecutableElement) enclosed;
                if (constructor.getParameters().isEmpty()) {
                    metadata.hasNoArgConstructor = true;
                } else {
                    metadata.constructors.add(collectConstructorInfo(constructor));
                }
            }
            // 收集字段
            else if (enclosed.getKind() == ElementKind.FIELD) {
                VariableElement field = (VariableElement) enclosed;
                if (!isStatic(field)) {
                    metadata.fields.add(collectFieldInfo(field));
                }
            }
            // 收集方法
            else if (enclosed.getKind() == ElementKind.METHOD) {
                ExecutableElement method = (ExecutableElement) enclosed;
                if (!isStatic(method) && !method.getSimpleName().toString().equals("<init>")) {
                    metadata.methods.add(collectMethodInfo(method));
                }
            }
        }

        classMetadataMap.put(className, metadata);
    }

    private ConstructorInfo collectConstructorInfo(ExecutableElement constructor) {
        ConstructorInfo info = new ConstructorInfo();
        info.parameterTypes = new ArrayList<>();
        for (VariableElement param : constructor.getParameters()) {
            info.parameterTypes.add(param.asType().toString());
        }
        return info;
    }

    private FieldInfo collectFieldInfo(VariableElement field) {
        FieldInfo info = new FieldInfo();
        info.name = field.getSimpleName().toString();
        info.type = field.asType().toString();
        info.isPrivate = field.getModifiers().contains(Modifier.PRIVATE);
        return info;
    }

    private MethodInfo collectMethodInfo(ExecutableElement method) {
        MethodInfo info = new MethodInfo();
        info.name = method.getSimpleName().toString();
        info.returnType = method.getReturnType().toString();
        info.parameterTypes = new ArrayList<>();
        for (VariableElement param : method.getParameters()) {
            info.parameterTypes.add(param.asType().toString());
        }
        return info;
    }

    private boolean isStatic(Element element) {
        return element.getModifiers().contains(Modifier.STATIC);
    }

    /**
     * 生成反射访问器类
     */
    private void generateReflectionAccessors() {
        for (ClassMetadata metadata : classMetadataMap.values()) {
            try {
                // 生成 BeanInstantiator
                if (metadata.hasNoArgConstructor) {
                    generateBeanInstantiator(metadata);
                }

                // 生成 FieldAccessor
                for (FieldInfo field : metadata.fields) {
                    generateFieldAccessor(metadata, field);
                }

                // 生成 MethodInvoker
                for (MethodInfo method : metadata.methods) {
                    generateMethodInvoker(metadata, method);
                }
            } catch (IOException e) {
                processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.ERROR,
                    "Failed to generate accessor for " + metadata.className + ": " + e.getMessage()
                );
            }
        }
    }

    /**
     * 生成 BeanInstantiator 类
     */
    private void generateBeanInstantiator(ClassMetadata metadata) throws IOException {
        String packageName = getPackageName(metadata.className);
        String simpleClassName = metadata.simpleName;
        String accessorClassName = packageName + ".aot." + simpleClassName + "Instantiator";

        FileObject file = processingEnv.getFiler().createSourceFile(accessorClassName);
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(file.openOutputStream()))) {
            writer.write("package " + packageName + ".aot;\n\n");
            writer.write("import com.dtc.framework.beans.factory.bytecode.BeanInstantiator;\n");
            writer.write("import " + metadata.className + ";\n\n");
            writer.write("/**\n");
            writer.write(" * AOT 生成的 BeanInstantiator\n");
            writer.write(" * 编译时生成，运行时直接使用，无需 ByteBuddy 动态生成\n");
            writer.write(" */\n");
            writer.write("public class " + simpleClassName + "Instantiator implements BeanInstantiator {\n");
            writer.write("    @Override\n");
            writer.write("    public Object newInstance() {\n");
            writer.write("        return new " + simpleClassName + "();\n");
            writer.write("    }\n");
            writer.write("}\n");
        }
    }

    /**
     * 生成 FieldAccessor 类
     */
    private void generateFieldAccessor(ClassMetadata metadata, FieldInfo field) throws IOException {
        String packageName = getPackageName(metadata.className);
        String simpleClassName = metadata.simpleName;
        String fieldAccessorClassName = packageName + ".aot." + simpleClassName + "_" + field.name + "FieldAccessor";

        FileObject file = processingEnv.getFiler().createSourceFile(fieldAccessorClassName);
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(file.openOutputStream()))) {
            writer.write("package " + packageName + ".aot;\n\n");
            writer.write("import com.dtc.framework.beans.factory.bytecode.FieldAccessor;\n");
            writer.write("import " + metadata.className + ";\n");
            writer.write("import java.lang.reflect.Field;\n\n");
            writer.write("/**\n");
            writer.write(" * AOT 生成的 FieldAccessor\n");
            writer.write(" * 编译时生成，运行时直接使用，无需 ByteBuddy 动态生成\n");
            writer.write(" */\n");
            writer.write("public class " + simpleClassName + "_" + field.name + "FieldAccessor implements FieldAccessor {\n");
            writer.write("    private static final Field field;\n");
            writer.write("    static {\n");
            writer.write("        try {\n");
            writer.write("            field = " + simpleClassName + ".class.getDeclaredField(\"" + field.name + "\");\n");
            writer.write("            field.setAccessible(true);\n");
            writer.write("        } catch (NoSuchFieldException e) {\n");
            writer.write("            throw new RuntimeException(e);\n");
            writer.write("        }\n");
            writer.write("    }\n\n");
            writer.write("    @Override\n");
            writer.write("    public void set(Object bean, Object value) {\n");
            writer.write("        try {\n");
            writer.write("            field.set(bean, value);\n");
            writer.write("        } catch (IllegalAccessException e) {\n");
            writer.write("            throw new RuntimeException(e);\n");
            writer.write("        }\n");
            writer.write("    }\n\n");
            writer.write("    @Override\n");
            writer.write("    public Object get(Object bean) {\n");
            writer.write("        try {\n");
            writer.write("            return field.get(bean);\n");
            writer.write("        } catch (IllegalAccessException e) {\n");
            writer.write("            throw new RuntimeException(e);\n");
            writer.write("        }\n");
            writer.write("    }\n");
            writer.write("}\n");
        }
    }

    /**
     * 生成 MethodInvoker 类
     */
    private void generateMethodInvoker(ClassMetadata metadata, MethodInfo method) throws IOException {
        String packageName = getPackageName(metadata.className);
        String simpleClassName = metadata.simpleName;
        String methodInvokerClassName = packageName + ".aot." + simpleClassName + "_" + method.name + "MethodInvoker";

        FileObject file = processingEnv.getFiler().createSourceFile(methodInvokerClassName);
        try (Writer writer = new BufferedWriter(new OutputStreamWriter(file.openOutputStream()))) {
            writer.write("package " + packageName + ".aot;\n\n");
            writer.write("import com.dtc.framework.beans.factory.bytecode.MethodInvoker;\n");
            writer.write("import " + metadata.className + ";\n");
            writer.write("import java.lang.reflect.Method;\n\n");
            writer.write("/**\n");
            writer.write(" * AOT 生成的 MethodInvoker\n");
            writer.write(" * 编译时生成，运行时直接使用，无需 ByteBuddy 动态生成\n");
            writer.write(" */\n");
            writer.write("public class " + simpleClassName + "_" + method.name + "MethodInvoker implements MethodInvoker {\n");
            writer.write("    private static final Method method;\n");
            writer.write("    static {\n");
            writer.write("        try {\n");
            writer.write("            method = " + simpleClassName + ".class.getDeclaredMethod(\"" + method.name + "\"");
            if (!method.parameterTypes.isEmpty()) {
                writer.write(", ");
                for (int i = 0; i < method.parameterTypes.size(); i++) {
                    if (i > 0) writer.write(", ");
                    writer.write("Class.forName(\"" + method.parameterTypes.get(i) + "\")");
                }
            }
            writer.write(");\n");
            writer.write("            method.setAccessible(true);\n");
            writer.write("        } catch (Exception e) {\n");
            writer.write("            throw new RuntimeException(e);\n");
            writer.write("        }\n");
            writer.write("    }\n\n");
            writer.write("    @Override\n");
            writer.write("    public Object invoke(Object target, Object... args) throws Throwable {\n");
            writer.write("        return method.invoke(target, args);\n");
            writer.write("    }\n");
            writer.write("}\n");
        }
    }

    /**
     * 生成反射元数据索引
     */
    private void generateMetadataIndex() {
        try {
            FileObject resource = processingEnv.getFiler().createResource(
                StandardLocation.CLASS_OUTPUT, "", "META-INF/dtc-reflection-metadata.index"
            );
            
            try (Writer writer = new BufferedWriter(new OutputStreamWriter(resource.openOutputStream()))) {
                for (ClassMetadata metadata : classMetadataMap.values()) {
                    writer.write(metadata.className);
                    writer.write("|");
                    writer.write(metadata.hasNoArgConstructor ? "1" : "0");
                    writer.write("|");
                    writer.write(String.valueOf(metadata.fields.size()));
                    writer.write("|");
                    writer.write(String.valueOf(metadata.methods.size()));
                    writer.write("\n");
                }
            }
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(
                Diagnostic.Kind.ERROR,
                "Failed to generate metadata index: " + e.getMessage()
            );
        }
    }

    private String getPackageName(String className) {
        int lastDot = className.lastIndexOf('.');
        return lastDot > 0 ? className.substring(0, lastDot) : "";
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    // 内部类：元数据
    static class ClassMetadata {
        String className;
        String simpleName;
        boolean hasNoArgConstructor;
        List<ConstructorInfo> constructors = new ArrayList<>();
        List<FieldInfo> fields = new ArrayList<>();
        List<MethodInfo> methods = new ArrayList<>();
    }

    static class ConstructorInfo {
        List<String> parameterTypes;
    }

    static class FieldInfo {
        String name;
        String type;
        boolean isPrivate;
    }

    static class MethodInfo {
        String name;
        String returnType;
        List<String> parameterTypes;
    }
}

