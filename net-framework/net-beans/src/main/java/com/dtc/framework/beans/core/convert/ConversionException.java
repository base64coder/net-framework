package com.dtc.framework.beans.core.convert;

/**
 * 类型转换异常
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ConversionException extends RuntimeException {
    
    public ConversionException(String message) {
        super(message);
    }
    
    public ConversionException(String message, Throwable cause) {
        super(message, cause);
    }
}

