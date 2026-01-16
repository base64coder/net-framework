package com.dtc.framework.context;

import com.dtc.api.annotations.Nullable;

import java.util.Locale;

/**
 * 消息解析策略接口
 * 支持消息的参数化和国际化
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface MessageSource {
    
    /**
     * 尝试解析消息。如果未找到消息，返回默认消息
     * 
     * @param code 消息代码，例如 'calculator.noRateSet'
     * @param args 将填充到消息中的参数数组（参数在消息中看起来像 "{0}", "{1,date}", "{2,time}"），如果没有则为 null
     * @param defaultMessage 如果查找失败要返回的默认消息
     * @param locale 进行查找的区域设置
     * @return 如果查找成功则返回解析的消息，否则返回作为参数传递的默认消息（可能为 null）
     */
    @Nullable String getMessage(String code, @Nullable Object[] args, @Nullable String defaultMessage, @Nullable Locale locale);
    
    /**
     * 尝试解析消息。如果找不到消息则视为错误
     * 
     * @param code 消息代码
     * @param args 参数数组，如果没有则为 null
     * @param locale 进行查找的区域设置
     * @return 解析的消息（不为 null）
     * @throws NoSuchMessageException 如果未找到对应的消息
     */
    String getMessage(String code, @Nullable Object[] args, @Nullable Locale locale) throws NoSuchMessageException;
    
    /**
     * 尝试解析消息，使用传入的 MessageSourceResolvable 参数中包含的所有属性
     * 
     * @param resolvable 存储解析消息所需属性的值对象（可能包括默认消息）
     * @param locale 进行查找的区域设置
     * @return 解析的消息（不为 null）
     * @throws NoSuchMessageException 如果未找到对应的消息（且 MessageSourceResolvable 未提供默认消息）
     */
    String getMessage(MessageSourceResolvable resolvable, @Nullable Locale locale) throws NoSuchMessageException;
    
    /**
     * 消息源可解析接口
     */
    interface MessageSourceResolvable {
        String[] getCodes();
        @Nullable Object[] getArguments();
        @Nullable String getDefaultMessage();
    }
    
    /**
     * 无消息异常
     */
    class NoSuchMessageException extends RuntimeException {
        public NoSuchMessageException(String code) {
            super("No message found under code '" + code + "'");
        }
        
        public NoSuchMessageException(String code, Locale locale) {
            super("No message found under code '" + code + "' for locale '" + locale + "'");
        }
    }
}

