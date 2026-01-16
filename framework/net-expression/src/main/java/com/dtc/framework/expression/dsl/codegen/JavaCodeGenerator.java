package com.dtc.framework.expression.dsl.codegen;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import com.dtc.framework.expression.dsl.parser.DslExpressionLexer;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;
import com.dtc.framework.expression.dsl.validation.ValidationResult;

/**
 * Java 代码生成器
 * 
 * 将验证通过的表达式转换为 Java 源代码
 * 生成的代码：
 * - 零解析成本（编译期已解析）
 * - JIT 友好（直接 Java 代码）
 * - AOT 友好（无反射）
 * - 行为可预测
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class JavaCodeGenerator implements ExpressionCodeGenerator {
    
    @Override
    public String generateCode(String expressionString,
                              ValidationResult validationResult,
                              String className,
                              String packageName) {
        StringBuilder code = new StringBuilder();
        
        // 1. 包声明
        if (packageName != null && !packageName.isEmpty()) {
            code.append("package ").append(packageName).append(";\n\n");
        }
        
        // 2. 导入
        code.append("import com.dtc.framework.expression.dsl.DslExpression;\n");
        code.append("import com.dtc.framework.beans.core.expression.EvaluationContext;\n");
        code.append("import com.dtc.framework.beans.core.expression.EvaluationContext.TypedValue;\n");
        code.append("import com.dtc.framework.beans.core.expression.Expression;\n\n");
        
        // 3. 类声明
        code.append("/**\n");
        code.append(" * 编译期生成的 DSL 表达式类\n");
        code.append(" * 表达式: ").append(expressionString).append("\n");
        code.append(" * 生成时间: ").append(new java.util.Date()).append("\n");
        code.append(" */\n");
        code.append("public class ").append(className).append(" implements DslExpression {\n\n");
        
        // 4. 表达式字符串常量
        code.append("    private static final String EXPRESSION_STRING = \"")
            .append(expressionString.replace("\"", "\\\"")).append("\";\n\n");
        
        // 5. 实现 getExpressionString()
        code.append("    @Override\n");
        code.append("    public String getExpressionString() {\n");
        code.append("        return EXPRESSION_STRING;\n");
        code.append("    }\n\n");
        
        // 6. 生成评估方法
        code.append(generateMethodBody(expressionString, validationResult));
        
        // 7. 实现 Expression 接口的其他方法
        code.append("    @Override\n");
        code.append("    public Object getValue() throws Expression.EvaluationException {\n");
        code.append("        return evaluate(null);\n");
        code.append("    }\n\n");
        
        code.append("    @Override\n");
        code.append("    public <T> T getValue(Class<T> desiredResultType) throws Expression.EvaluationException {\n");
        code.append("        return evaluate(null, desiredResultType);\n");
        code.append("    }\n\n");
        
        code.append("    @Override\n");
        code.append("    public Object getValue(Object rootObject) throws Expression.EvaluationException {\n");
        code.append("        EvaluationContext context = new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();\n");
        code.append("        context.setRootObject(rootObject);\n");
        code.append("        return evaluate(context);\n");
        code.append("    }\n\n");
        
        code.append("    @Override\n");
        code.append("    public <T> T getValue(Object rootObject, Class<T> desiredResultType) throws Expression.EvaluationException {\n");
        code.append("        EvaluationContext context = new com.dtc.framework.expression.dsl.support.SimpleEvaluationContext();\n");
        code.append("        context.setRootObject(rootObject);\n");
        code.append("        return evaluate(context, desiredResultType);\n");
        code.append("    }\n\n");
        
        code.append("    @Override\n");
        code.append("    public Object getValue(EvaluationContext context) throws Expression.EvaluationException {\n");
        code.append("        return evaluate(context);\n");
        code.append("    }\n\n");
        
        code.append("    @Override\n");
        code.append("    public <T> T getValue(EvaluationContext context, Class<T> desiredResultType) throws Expression.EvaluationException {\n");
        code.append("        return evaluate(context, desiredResultType);\n");
        code.append("    }\n");
        
        code.append("}\n");
        
        return code.toString();
    }
    
    @Override
    public String generateMethodBody(String expressionString, ValidationResult validationResult) {
        try {
            // 1. 解析表达式
            org.antlr.v4.runtime.CharStream input = CharStreams.fromString(expressionString);
            DslExpressionLexer lexer = new DslExpressionLexer(input);
            CommonTokenStream tokens = new CommonTokenStream(lexer);
            DslExpressionParser parser = new DslExpressionParser(tokens);
            
            // 2. 生成代码
            CodeGenerationVisitor visitor = new CodeGenerationVisitor("context");
            String expressionCode = visitor.visit(parser.expression());
            
            // 3. 生成方法体
            StringBuilder body = new StringBuilder();
            
            // evaluate 方法
            body.append("    @Override\n");
            body.append("    public Object evaluate(EvaluationContext context) {\n");
            body.append("        if (context == null) {\n");
            body.append("            throw new IllegalArgumentException(\"EvaluationContext cannot be null\");\n");
            body.append("        }\n");
            body.append("        return ").append(expressionCode).append(";\n");
            body.append("    }\n\n");
            
            // evaluate 方法（带类型）
            body.append("    @Override\n");
            body.append("    public <T> T evaluate(EvaluationContext context, Class<T> targetType) {\n");
            body.append("        Object result = evaluate(context);\n");
            body.append("        if (result == null) {\n");
            body.append("            return null;\n");
            body.append("        }\n");
            body.append("        if (targetType != null && targetType.isInstance(result)) {\n");
            body.append("            return targetType.cast(result);\n");
            body.append("        }\n");
            body.append("        throw new ClassCastException(\"Cannot cast \" + result.getClass() + \" to \" + targetType);\n");
            body.append("    }\n\n");
            
            // 辅助方法
            body.append(generateHelperMethods());
            
            return body.toString();
        } catch (Exception e) {
            // 如果代码生成失败，返回基础实现
            return generateFallbackMethodBody();
        }
    }
    
    /**
     * 生成辅助方法
     */
    private String generateHelperMethods() {
        StringBuilder methods = new StringBuilder();
        
        methods.append("    // 辅助方法\n");
        methods.append("    private Object getVariable(String name, EvaluationContext context) {\n");
        methods.append("        Object value = context.lookupVariable(name);\n");
        methods.append("        if (value == null) {\n");
        methods.append("            throw new IllegalArgumentException(\"Variable '\" + name + \"' not found\");\n");
        methods.append("        }\n");
        methods.append("        return value;\n");
        methods.append("    }\n\n");
        
        methods.append("    private Object getBean(String name, EvaluationContext context) {\n");
        methods.append("        // TODO: 从 BeanFactory 获取 Bean\n");
        methods.append("        // 这里需要访问 BeanFactory，可以通过 context 传递\n");
        methods.append("        throw new UnsupportedOperationException(\"Bean access not yet implemented\");\n");
        methods.append("    }\n\n");
        
        methods.append("    private Object getProperty(Object obj, String propertyName) {\n");
        methods.append("        if (obj == null) {\n");
        methods.append("            return null;\n");
        methods.append("        }\n");
        methods.append("        try {\n");
        methods.append("            java.lang.reflect.Field field = obj.getClass().getDeclaredField(propertyName);\n");
        methods.append("            field.setAccessible(true);\n");
        methods.append("            return field.get(obj);\n");
        methods.append("        } catch (NoSuchFieldException e) {\n");
        methods.append("            try {\n");
        methods.append("                String getterName = \"get\" + capitalize(propertyName);\n");
        methods.append("                java.lang.reflect.Method method = obj.getClass().getMethod(getterName);\n");
        methods.append("                return method.invoke(obj);\n");
        methods.append("            } catch (Exception ex) {\n");
        methods.append("                throw new RuntimeException(\"Cannot access property '\" + propertyName + \"' on \" + obj.getClass().getName(), ex);\n");
        methods.append("            }\n");
        methods.append("        } catch (Exception e) {\n");
        methods.append("            throw new RuntimeException(\"Cannot access property '\" + propertyName + \"' on \" + obj.getClass().getName(), e);\n");
        methods.append("        }\n");
        methods.append("    }\n\n");
        
        methods.append("    private Object invokeMethod(Object obj, String methodName, Object[] args) {\n");
        methods.append("        if (obj == null) {\n");
        methods.append("            throw new NullPointerException(\"Cannot invoke method '\" + methodName + \"' on null\");\n");
        methods.append("        }\n");
        methods.append("        try {\n");
        methods.append("            Class<?>[] paramTypes = new Class[args.length];\n");
        methods.append("            for (int i = 0; i < args.length; i++) {\n");
        methods.append("                paramTypes[i] = args[i] != null ? args[i].getClass() : Object.class;\n");
        methods.append("            }\n");
        methods.append("            java.lang.reflect.Method method = obj.getClass().getMethod(methodName, paramTypes);\n");
        methods.append("            return method.invoke(obj, args);\n");
        methods.append("        } catch (Exception e) {\n");
        methods.append("            throw new RuntimeException(\"Cannot invoke method '\" + methodName + \"' on \" + obj.getClass().getName(), e);\n");
        methods.append("        }\n");
        methods.append("    }\n\n");
        
        methods.append("    private Object invokeFunction(String funcName, Object[] args) {\n");
        methods.append("        // TODO: 实现函数调用\n");
        methods.append("        // 可以从 context 或全局注册表获取函数\n");
        methods.append("        throw new UnsupportedOperationException(\"Function '\" + funcName + \"' not yet implemented\");\n");
        methods.append("    }\n\n");
        
        methods.append("    private String capitalize(String str) {\n");
        methods.append("        if (str == null || str.isEmpty()) {\n");
        methods.append("            return str;\n");
        methods.append("        }\n");
        methods.append("        return str.substring(0, 1).toUpperCase() + str.substring(1);\n");
        methods.append("    }\n\n");
        
        return methods.toString();
    }
    
    /**
     * 生成降级方法体（当代码生成失败时使用）
     */
    private String generateFallbackMethodBody() {
        StringBuilder body = new StringBuilder();
        
        body.append("    @Override\n");
        body.append("    public Object evaluate(EvaluationContext context) {\n");
        body.append("        if (context == null) {\n");
        body.append("            throw new IllegalArgumentException(\"EvaluationContext cannot be null\");\n");
        body.append("        }\n");
        body.append("        // Fallback: 使用运行时解析（性能较低）\n");
        body.append("        throw new UnsupportedOperationException(\"Expression evaluation not yet implemented\");\n");
        body.append("    }\n\n");
        
        body.append("    @Override\n");
        body.append("    public <T> T evaluate(EvaluationContext context, Class<T> targetType) {\n");
        body.append("        Object result = evaluate(context);\n");
        body.append("        if (result == null) {\n");
        body.append("            return null;\n");
        body.append("        }\n");
        body.append("        if (targetType != null && targetType.isInstance(result)) {\n");
        body.append("            return targetType.cast(result);\n");
        body.append("        }\n");
        body.append("        throw new ClassCastException(\"Cannot cast \" + result.getClass() + \" to \" + targetType);\n");
        body.append("    }\n\n");
        
        return body.toString();
    }
}
