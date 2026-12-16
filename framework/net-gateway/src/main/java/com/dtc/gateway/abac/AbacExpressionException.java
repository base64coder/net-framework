package com.dtc.gateway.abac;

/**
 * 边缘级受控 ABAC 表达式语法或节点上限（{@code <= 32}）违规异常。
 */
public class AbacExpressionException extends RuntimeException {

    public AbacExpressionException(String message) {
        super(message);
    }
}
