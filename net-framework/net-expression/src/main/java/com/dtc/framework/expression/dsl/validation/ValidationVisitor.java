package com.dtc.framework.expression.dsl.validation;

import java.util.HashSet;
import java.util.Set;

import org.antlr.v4.runtime.tree.ParseTree;

import com.dtc.framework.expression.dsl.parser.DslExpressionBaseVisitor;
import com.dtc.framework.expression.dsl.parser.DslExpressionParser;

/**
 * 验证访问器
 * 
 * 遍历 AST 并执行验证：
 * - 变量存在性检查
 * - 类型匹配检查
 * - 函数注册检查
 * - 永远为 false 的条件检测
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ValidationVisitor extends DslExpressionBaseVisitor<InferredType> {
    
    private final ValidationContext context;
    private final Set<ExpressionValidator.ValidationError> errors = new HashSet<>();
    private InferredType inferredType;
    
    public ValidationVisitor(ValidationContext context) {
        this.context = context;
    }
    
    @Override
    public InferredType visitVariableReference(DslExpressionParser.VariableReferenceContext ctx) {
        String varName = ctx.getText();
        
        // 检查 Bean 引用
        if (varName.startsWith("@")) {
            String beanName = varName.substring(1);
            if (!context.hasBean(beanName)) {
                errors.add(new ExpressionValidator.ValidationError(
                    ExpressionValidator.ValidationError.ErrorType.UNKNOWN_VARIABLE,
                    "Bean '" + beanName + "' not found",
                    ctx.getStart().getLine(),
                    ctx.getStart().getCharPositionInLine()
                ));
                return new InferredType("Object", true);
            }
            // 获取 Bean 类型
            String beanType = context.getBeanDefinitions().get(beanName);
            return new InferredType(beanType, false);
        }
        
        // 检查普通变量
        if (!context.hasVariable(varName)) {
            errors.add(new ExpressionValidator.ValidationError(
                ExpressionValidator.ValidationError.ErrorType.UNKNOWN_VARIABLE,
                "Variable '" + varName + "' not found",
                ctx.getStart().getLine(),
                ctx.getStart().getCharPositionInLine()
            ));
            return new InferredType("Object", true);
        }
        
        ValidationContext.VariableInfo varInfo = context.getAvailableVariables().get(varName);
        return new InferredType(varInfo.getTypeName(), varInfo.isNullable());
    }
    
    @Override
    public InferredType visitFunctionCall(DslExpressionParser.FunctionCallContext ctx) {
        // 构建函数名（支持 Compare.ge 格式）
        String funcName;
        if (ctx.IDENTIFIER().size() == 2) {
            funcName = ctx.IDENTIFIER(0).getText() + "." + ctx.IDENTIFIER(1).getText();
        } else {
            funcName = ctx.IDENTIFIER(0).getText();
        }
        
        // 检查函数是否在白名单中
        if (!context.hasFunction(funcName)) {
            errors.add(new ExpressionValidator.ValidationError(
                ExpressionValidator.ValidationError.ErrorType.UNKNOWN_FUNCTION,
                "Function '" + funcName + "' is not in the whitelist. " +
                "Only builtin functions are allowed. " +
                "Method calls, property access, and static class access are prohibited.",
                ctx.getStart().getLine(),
                ctx.getStart().getCharPositionInLine()
            ));
            return new InferredType("Object", true);
        }
        
        ValidationContext.FunctionInfo funcInfo = context.getRegisteredFunctions().get(funcName);
        
        // 验证参数数量
        int argCount = ctx.argumentList() != null ? ctx.argumentList().expression().size() : 0;
        int expectedArity = funcInfo.getParameterTypes().length;
        
        // 对于可变参数函数（arity == -1），跳过参数数量检查
        if (expectedArity != -1 && argCount != expectedArity) {
            errors.add(new ExpressionValidator.ValidationError(
                ExpressionValidator.ValidationError.ErrorType.TYPE_MISMATCH,
                "Function '" + funcName + "' expects " + expectedArity + 
                " arguments, but got " + argCount,
                ctx.getStart().getLine(),
                ctx.getStart().getCharPositionInLine()
            ));
        }
        
        // 验证参数（递归验证嵌套函数调用）
        if (ctx.argumentList() != null) {
            for (DslExpressionParser.ExpressionContext argExpr : ctx.argumentList().expression()) {
                visit(argExpr); // 递归验证参数
            }
        }
        
        return new InferredType(funcInfo.getReturnType(), funcInfo.isNullable());
    }
    
    @Override
    public InferredType visitLogicalOrExpression(DslExpressionParser.LogicalOrExpressionContext ctx) {
        // 检查永远为 false 的条件
        if (ctx.logicalAndExpression().size() > 1) {
            // TODO: 实现条件常量折叠检测
        }
        InferredType result = super.visitLogicalOrExpression(ctx);
        if (inferredType == null) {
            inferredType = result;
        }
        return result;
    }
    
    @Override
    public InferredType visitLiteral(DslExpressionParser.LiteralContext ctx) {
        if (ctx.STRING_LITERAL() != null) {
            return new InferredType("String", false);
        } else if (ctx.NUMBER_LITERAL() != null) {
            return new InferredType("Number", false);
        } else if (ctx.BOOLEAN_LITERAL() != null) {
            return new InferredType("Boolean", false);
        } else if (ctx.NULL_LITERAL() != null) {
            return new InferredType("Object", true);
        }
        return new InferredType("Object", true);
    }
    
    @Override
    public InferredType visitPropertyAccess(DslExpressionParser.PropertyAccessContext ctx) {
        InferredType objectType = visit(ctx.primaryExpression());
        // TODO: 根据对象类型推断属性类型
        return new InferredType("Object", true);
    }
    
    @Override
    public InferredType visitMethodCall(DslExpressionParser.MethodCallContext ctx) {
        InferredType objectType = visit(ctx.primaryExpression());
        // TODO: 根据对象类型和方法名推断返回类型
        return new InferredType("Object", true);
    }
    
    @Override
    public InferredType visitTernaryExpression(DslExpressionParser.TernaryExpressionContext ctx) {
        InferredType conditionType = visit(ctx.expression(0));
        InferredType trueType = visit(ctx.expression(1));
        InferredType falseType = visit(ctx.expression(2));
        
        // 检查条件是否永远为 false
        if (conditionType != null && "Boolean".equals(conditionType.getTypeName()) && 
            !conditionType.isNullable()) {
            // TODO: 常量折叠检测
        }
        
        // 返回两个分支的公共类型
        return new InferredType("Object", trueType.isNullable() || falseType.isNullable());
    }
    
    public Set<ExpressionValidator.ValidationError> getErrors() {
        return errors;
    }
    
    public InferredType getInferredType() {
        return inferredType;
    }
}
