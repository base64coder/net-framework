grammar DslExpression;

@header {
package com.dtc.framework.expression.dsl.parser;
}

// 受限 DSL 语法规则
// 设计原则：
// 1. 不接收字符串表达式，只接收函数引用
// 2. 禁止方法调用（foo.bar()）
// 3. 禁止静态类访问（T(java.lang.Math)）
// 4. 禁止属性访问（user.name）
// 5. 所有操作都通过函数式调用实现
// 6. 编译期完成全部校验

expression
    : functionCall EOF
    ;

// 函数调用（唯一入口）
functionCall
    : IDENTIFIER ('.' IDENTIFIER)? '(' argumentList? ')'
    ;

argumentList
    : argument (',' argument)*
    ;

// 参数只能是：字面量、变量引用、函数调用
argument
    : literal
    | variableReference
    | functionCall
    | '(' expression ')'
    ;

// 字面量
literal
    : STRING_LITERAL
    | NUMBER_LITERAL
    | BOOLEAN_LITERAL
    | NULL_LITERAL
    ;

// 变量引用（只支持简单变量和 Bean 引用）
variableReference
    : IDENTIFIER
    | '@' IDENTIFIER  // Bean 引用: @beanName
    ;

// 词法规则
STRING_LITERAL
    : '"' (~["\\] | '\\' .)* '"'
    | '\'' (~['\\] | '\\' .)* '\''
    ;

NUMBER_LITERAL
    : [0-9]+ ('.' [0-9]+)? ([eE] [+-]? [0-9]+)?
    ;

BOOLEAN_LITERAL
    : 'true'
    | 'false'
    ;

NULL_LITERAL
    : 'null'
    ;

IDENTIFIER
    : [a-zA-Z_$][a-zA-Z0-9_$]*
    ;

WS
    : [ \t\r\n]+ -> skip
    ;

COMMENT
    : '//' ~[\r\n]* -> skip
    | '/*' .*? '*/' -> skip
    ;
