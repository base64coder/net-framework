package com.dtc.framework.expression.dsl.processor;

import java.io.IOException;
import java.io.Writer;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import com.dtc.annotations.ioc.Value;
import com.dtc.framework.expression.dsl.codegen.ExpressionCodeGenerator;
import com.dtc.framework.expression.dsl.codegen.JavaCodeGenerator;
import com.dtc.framework.expression.dsl.validation.ExpressionValidator;
import com.dtc.framework.expression.dsl.validation.ValidationContext;
import com.dtc.framework.expression.dsl.validation.ValidationContextBuilder;
import com.google.auto.service.AutoService;

/**
 * DSL 表达式编译期处理器
 * 
 * 功能：
 * 1. 扫描所有 @Value 注解（只处理 DSL 表达式）
 * 2. 解析和验证 DSL 表达式
 * 3. 生成表达式评估类（零运行时解析成本）
 * 4. 编译期类型检查
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@AutoService(Processor.class)
@SupportedAnnotationTypes({
    "com.dtc.annotations.ioc.Value"
})
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public class DslExpressionProcessor extends AbstractProcessor {
    
    private static final String GENERATED_CLASS_SUFFIX = "$DslExpression";
    
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            return false;
        }
        
        try {
            // 1. 构建验证上下文
            ValidationContext validationContext = ValidationContextBuilder.build(processingEnv, roundEnv);
            
            // 2. 创建验证器和代码生成器
            ExpressionValidator validator = new AntlrExpressionValidator();
            ExpressionCodeGenerator codeGenerator = new JavaCodeGenerator();
            
            // 3. 处理所有 @Value 注解（只处理 DSL 表达式，即 #{...} 格式）
            for (Element element : roundEnv.getElementsAnnotatedWith(Value.class)) {
                processValueAnnotation(element, validationContext, validator, codeGenerator);
            }
            
            return true;
        } catch (Exception e) {
            processingEnv.getMessager().printMessage(
                Diagnostic.Kind.ERROR,
                "Failed to process DSL expressions: " + e.getMessage()
            );
            return false;
        }
    }
    
    /**
     * 处理单个 @Value 注解
     * 只处理 DSL 表达式（#{...} 格式），忽略属性占位符（${...} 格式）
     */
    private void processValueAnnotation(Element element, 
                                       ValidationContext validationContext,
                                       ExpressionValidator validator,
                                       ExpressionCodeGenerator codeGenerator) {
        Value value = element.getAnnotation(Value.class);
        if (value == null) {
            return;
        }
        
        String expressionString = value.value();
        
        // 只处理 DSL 表达式（#{...} 格式）
        if (!expressionString.startsWith("#{") || !expressionString.endsWith("}")) {
            // 属性占位符（${...} 格式），跳过
            return;
        }
        
        // 提取 DSL 表达式内容（移除 #{ 和 }）
        expressionString = expressionString.substring(2, expressionString.length() - 1).trim();
        
        boolean lenient = false; // 严格模式，编译期验证失败时抛出错误
        
        // 1. 验证表达式
        ExpressionValidator.ValidationResult validationResult = 
            validator.validate(expressionString, validationContext);
        
        // 2. 检查验证结果
        if (!validationResult.isValid()) {
            if (lenient) {
                // 宽松模式：生成运行时验证代码
                processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.WARNING,
                    "DSL expression validation failed: " + validationResult.getErrors(),
                    element
                );
            } else {
                // 严格模式：抛出编译错误
                for (ExpressionValidator.ValidationError error : validationResult.getErrors()) {
                    processingEnv.getMessager().printMessage(
                        Diagnostic.Kind.ERROR,
                        "DSL expression error: " + error.getMessage() + 
                        " (line " + error.getLine() + ", column " + error.getColumn() + ")",
                        element
                    );
                }
                return;
            }
        }
        
        // 3. 生成表达式类
        try {
            generateExpressionClass(element, expressionString, validationResult, codeGenerator);
        } catch (IOException e) {
            processingEnv.getMessager().printMessage(
                Diagnostic.Kind.ERROR,
                "Failed to generate expression class: " + e.getMessage(),
                element
            );
        }
    }
    
    /**
     * 生成表达式类
     */
    private void generateExpressionClass(Element element,
                                        String expressionString,
                                        ExpressionValidator.ValidationResult validationResult,
                                        ExpressionCodeGenerator codeGenerator) throws IOException {
        // 获取包名和类名
        TypeElement enclosingClass = (TypeElement) element.getEnclosingElement();
        String packageName = getPackageName(enclosingClass);
        String simpleClassName = enclosingClass.getSimpleName().toString();
        String fieldName = element.getSimpleName().toString();
        
        // 生成唯一类名
        String generatedClassName = simpleClassName + "_" + fieldName + GENERATED_CLASS_SUFFIX;
        String fullClassName = packageName.isEmpty() ? generatedClassName : packageName + "." + generatedClassName;
        
        // 创建 Java 文件
        JavaFileObject file = processingEnv.getFiler().createSourceFile(fullClassName, element);
        
        try (Writer writer = file.openWriter()) {
            // 生成代码
            String code = codeGenerator.generateCode(
                expressionString, 
                validationResult, 
                generatedClassName, 
                packageName
            );
            writer.write(code);
        }
    }
    
    /**
     * 获取包名
     */
    private String getPackageName(TypeElement typeElement) {
        Element enclosing = typeElement.getEnclosingElement();
        while (enclosing != null && enclosing.getKind() != javax.lang.model.element.ElementKind.PACKAGE) {
            enclosing = enclosing.getEnclosingElement();
        }
        if (enclosing != null) {
            return ((javax.lang.model.element.PackageElement) enclosing).getQualifiedName().toString();
        }
        return "";
    }
}
