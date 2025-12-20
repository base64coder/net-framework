package com.dtc.framework.expression.dsl.codegen;

import com.dtc.framework.expression.dsl.parser.DslExpressionBaseVisitor;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;

/**
 * 代码生成访问器
 * 
 * 遍历 AST 并生成 Java 代码
 * 
 * 注意：DSL 现在只支持函数调用，所有操作都通过函数实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class CodeGenerationVisitor extends DslExpressionBaseVisitor<String> {
    
    private final String contextVarName;
    
    public CodeGenerationVisitor(String contextVarName) {
        this.contextVarName = contextVarName;
    }
    
    @Override
    public String visitExpression(DslExpressionParser.ExpressionContext ctx) {
        // 表达式只能是函数调用
        return visit(ctx.functionCall());
    }
    
    @Override
    public String visitFunctionCall(DslExpressionParser.FunctionCallContext ctx) {
        // 构建函数名（支持 Compare.ge 格式）
        String funcName;
        if (ctx.IDENTIFIER().size() == 2) {
            funcName = ctx.IDENTIFIER(0).getText() + "." + ctx.IDENTIFIER(1).getText();
        } else {
            funcName = ctx.IDENTIFIER(0).getText();
        }
        
        // 生成函数调用代码
        // 格式：BuiltinFunctions.FUNCTION_NAME.apply(context, new Object[]{...})
        StringBuilder code = new StringBuilder();
        
        // 处理嵌套函数名（如 Compare.ge）
        String[] parts = funcName.split("\\.");
        if (parts.length == 2) {
            // Compare.ge -> BuiltinFunctions.Compare.GE
            String className = parts[0];
            String methodName = parts[1];
            code.append("com.dtc.framework.expression.dsl.functions.BuiltinFunctions.")
                .append(className).append(".")
                .append(methodName.toUpperCase());
        } else {
            // And -> BuiltinFunctions.AND
            code.append("com.dtc.framework.expression.dsl.functions.BuiltinFunctions.")
                .append(funcName.toUpperCase());
        }
        
        // 生成参数数组
        code.append(".apply(").append(contextVarName);
        if (ctx.argumentList() != null && ctx.argumentList().argument() != null) {
            code.append(", new Object[]{");
            for (int i = 0; i < ctx.argumentList().argument().size(); i++) {
                if (i > 0) {
                    code.append(", ");
                }
                // 参数可能是函数调用、字面量或变量
                code.append(visit(ctx.argumentList().argument(i)));
            }
            code.append("}");
        } else {
            code.append(", new Object[0]");
        }
        code.append(")");
        
        return code.toString();
    }
    
    @Override
    public String visitVariableReference(DslExpressionParser.VariableReferenceContext ctx) {
        String varName = ctx.getText();
        
        if (varName.startsWith("@")) {
            // Bean 引用: @beanName
            String beanName = varName.substring(1);
            return "getBean(\"" + beanName + "\", " + contextVarName + ")";
        } else {
            // 普通变量
            return "getVariable(\"" + varName + "\", " + contextVarName + ")";
        }
    }
    
    @Override
    public String visitLiteral(DslExpressionParser.LiteralContext ctx) {
        if (ctx.STRING_LITERAL() != null) {
            String str = ctx.STRING_LITERAL().getText();
            // 移除引号并转义
            str = str.substring(1, str.length() - 1);
            return "\"" + str.replace("\"", "\\\"").replace("\\", "\\\\") + "\"";
        } else if (ctx.NUMBER_LITERAL() != null) {
            return ctx.NUMBER_LITERAL().getText();
        } else if (ctx.BOOLEAN_LITERAL() != null) {
            return ctx.BOOLEAN_LITERAL().getText();
        } else if (ctx.NULL_LITERAL() != null) {
            return "null";
        }
        return "null";
    }
    
    @Override
    public String visitArgument(DslExpressionParser.ArgumentContext ctx) {
        if (ctx.literal() != null) {
            return visit(ctx.literal());
        } else if (ctx.variableReference() != null) {
            return visit(ctx.variableReference());
        } else if (ctx.functionCall() != null) {
            return visit(ctx.functionCall());
        } else if (ctx.expression() != null) {
            return "(" + visit(ctx.expression()) + ")";
        }
        return "null";
    }
}
