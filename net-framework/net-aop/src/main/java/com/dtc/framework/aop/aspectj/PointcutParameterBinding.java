package com.dtc.framework.aop.aspectj;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 切点参数绑定工具
 * 用于从切点表达式中提取参数绑定信息，并在运行时绑定参数值
 * 
 * 支持 AspectJ 的 args 切点原语中的参数绑定，例如：
 * - args(name, age) - 绑定第一个参数为 name，第二个参数为 age
 * - args(.., id) - 绑定最后一个参数为 id
 * 
 * 参考 Spring Framework 的参数绑定实现
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class PointcutParameterBinding {
    
    private static final Logger log = LoggerFactory.getLogger(PointcutParameterBinding.class);
    
    /**
     * 从切点表达式中提取参数绑定信息
     * 
     * 支持多种格式：
     * - args(name, age) - 绑定第一个参数为 name，第二个参数为 age
     * - args(.., id) - 绑定最后一个参数为 id
     * - args(name, .., age) - 绑定第一个和最后一个参数
     * - args(String name, int age) - 类型匹配和参数绑定
     * 
     * @param expression 切点表达式，例如 "execution(* com.example.Service.*(..)) && args(name, age)"
     * @return 参数绑定映射，键为参数名，值为参数索引
     */
    public static Map<String, Integer> extractParameterBindings(String expression) {
        Map<String, Integer> bindings = new HashMap<>();
        
        if (expression == null || expression.isEmpty()) {
            return bindings;
        }
        
        // 查找所有 args 切点原语（可能有多个）
        int searchStart = 0;
        while (true) {
            int argsIndex = expression.indexOf("args(", searchStart);
            if (argsIndex == -1) {
                break;
            }
            
            // 提取 args 表达式的内容
            int start = argsIndex + 5; // "args(" 的长度
            int end = findMatchingParenthesis(expression, start);
            if (end == -1) {
                break;
            }
            
            String argsContent = expression.substring(start, end).trim();
            parseArgsContent(argsContent, bindings);
            
            searchStart = end + 1;
        }
        
        return bindings;
    }
    
    /**
     * 查找匹配的右括号
     */
    private static int findMatchingParenthesis(String expression, int start) {
        int depth = 1;
        for (int i = start; i < expression.length(); i++) {
            char c = expression.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }
    
    /**
     * 解析 args 内容
     */
    private static void parseArgsContent(String argsContent, Map<String, Integer> bindings) {
        // 处理通配符和参数绑定
        // 支持：name, age, .., id, String name, int age 等格式
        
        // 先检查是否有类型声明（如 String name）
        if (argsContent.contains(" ")) {
            // 有类型声明，需要解析类型和参数名
            String[] parts = argsContent.split(",");
            int paramIndex = 0;
            
            for (String part : parts) {
                part = part.trim();
                
                if ("..".equals(part)) {
                    // 通配符，跳过参数索引
                    paramIndex++;
                } else {
                    // 解析类型和参数名（如 "String name" -> name）
                    String[] tokens = part.split("\\s+");
                    if (tokens.length >= 2) {
                        // 有类型声明，最后一个 token 是参数名
                        String paramName = tokens[tokens.length - 1];
                        if (isValidParameterName(paramName)) {
                            bindings.put(paramName, paramIndex);
                        }
                    } else if (tokens.length == 1) {
                        // 只有参数名或类型
                        String token = tokens[0];
                        if (isValidParameterName(token)) {
                            bindings.put(token, paramIndex);
                        }
                    }
                    paramIndex++;
                }
            }
        } else {
            // 没有类型声明，直接解析参数名
            String[] parts = argsContent.split(",");
            int paramIndex = 0;
            
            for (String part : parts) {
                part = part.trim();
                
                if ("..".equals(part)) {
                    // 通配符，跳过参数索引
                    paramIndex++;
                } else if (isValidParameterName(part)) {
                    // 参数绑定
                    bindings.put(part, paramIndex);
                    paramIndex++;
                } else {
                    // 可能是类型匹配，跳过
                    paramIndex++;
                }
            }
        }
    }
    
    /**
     * 检查是否是有效的参数名
     * 参数名应该是有效的 Java 标识符
     */
    private static boolean isValidParameterName(String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        
        // 检查是否是 Java 标识符
        if (!Character.isJavaIdentifierStart(name.charAt(0))) {
            return false;
        }
        
        for (int i = 1; i < name.length(); i++) {
            if (!Character.isJavaIdentifierPart(name.charAt(i))) {
                return false;
            }
        }
        
        // 排除关键字和特殊值
        return !name.equals("..") && 
               !name.equals("this") && 
               !name.equals("target") &&
               !name.equals("args");
    }
    
    /**
     * 根据参数绑定信息，从方法参数中提取绑定的值
     * 
     * @param method 目标方法
     * @param arguments 方法参数
     * @param bindings 参数绑定映射
     * @return 绑定的参数值映射
     */
    public static Map<String, Object> bindParameters(Method method, Object[] arguments, Map<String, Integer> bindings) {
        Map<String, Object> boundValues = new HashMap<>();
        
        if (arguments == null || bindings == null || bindings.isEmpty()) {
            return boundValues;
        }
        
        for (Map.Entry<String, Integer> entry : bindings.entrySet()) {
            String paramName = entry.getKey();
            Integer paramIndex = entry.getValue();
            
            if (paramIndex >= 0 && paramIndex < arguments.length) {
                boundValues.put(paramName, arguments[paramIndex]);
            }
        }
        
        return boundValues;
    }
    
    /**
     * 从切点表达式中提取返回值绑定
     * 
     * @param expression 切点表达式
     * @return 返回值绑定名称，如果不存在则返回 null
     */
    public static String extractReturnValueBinding(String expression) {
        if (expression == null || expression.isEmpty()) {
            return null;
        }
        
        // 查找 returning 关键字（通常在 @AfterReturning 中使用）
        // 格式：returning="result"
        int returningIndex = expression.indexOf("returning");
        if (returningIndex == -1) {
            return null;
        }
        
        // 提取返回值绑定名称
        int start = returningIndex + 9; // "returning" 的长度
        int equalsIndex = expression.indexOf("=", start);
        if (equalsIndex == -1) {
            return null;
        }
        
        int valueStart = equalsIndex + 1;
        // 跳过引号
        if (valueStart < expression.length() && expression.charAt(valueStart) == '"') {
            valueStart++;
        }
        
        int valueEnd = expression.indexOf("\"", valueStart);
        if (valueEnd == -1) {
            valueEnd = expression.indexOf(" ", valueStart);
            if (valueEnd == -1) {
                valueEnd = expression.length();
            }
        }
        
        if (valueEnd > valueStart) {
            return expression.substring(valueStart, valueEnd).trim();
        }
        
        return null;
    }
    
    /**
     * 从切点表达式中提取异常绑定
     * 
     * @param expression 切点表达式
     * @return 异常绑定名称，如果不存在则返回 null
     */
    public static String extractExceptionBinding(String expression) {
        if (expression == null || expression.isEmpty()) {
            return null;
        }
        
        // 查找 throwing 关键字（通常在 @AfterThrowing 中使用）
        // 格式：throwing="ex"
        int throwingIndex = expression.indexOf("throwing");
        if (throwingIndex == -1) {
            return null;
        }
        
        // 提取异常绑定名称
        int start = throwingIndex + 8; // "throwing" 的长度
        int equalsIndex = expression.indexOf("=", start);
        if (equalsIndex == -1) {
            return null;
        }
        
        int valueStart = equalsIndex + 1;
        // 跳过引号
        if (valueStart < expression.length() && expression.charAt(valueStart) == '"') {
            valueStart++;
        }
        
        int valueEnd = expression.indexOf("\"", valueStart);
        if (valueEnd == -1) {
            valueEnd = expression.indexOf(" ", valueStart);
            if (valueEnd == -1) {
                valueEnd = expression.length();
            }
        }
        
        if (valueEnd > valueStart) {
            return expression.substring(valueStart, valueEnd).trim();
        }
        
        return null;
    }
}
