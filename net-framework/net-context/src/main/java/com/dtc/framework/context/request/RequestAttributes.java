package com.dtc.framework.context.request;

/**
 * 请求属性接口
 * 用于存储请求和会话级别的属性
 * 
 * 参考 Spring Framework 的 RequestAttributes 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public interface RequestAttributes {
    
    /**
     * Request scope 常量
     */
    int SCOPE_REQUEST = 0;
    
    /**
     * Session scope 常量
     */
    int SCOPE_SESSION = 1;
    
    /**
     * 获取属性值
     * 
     * @param name 属性名称
     * @param scope 作用域（SCOPE_REQUEST 或 SCOPE_SESSION）
     * @return 属性值，如果不存在则返回 null
     */
    Object getAttribute(String name, int scope);
    
    /**
     * 设置属性值
     * 
     * @param name 属性名称
     * @param value 属性值
     * @param scope 作用域（SCOPE_REQUEST 或 SCOPE_SESSION）
     */
    void setAttribute(String name, Object value, int scope);
    
    /**
     * 移除属性
     * 
     * @param name 属性名称
     * @param scope 作用域（SCOPE_REQUEST 或 SCOPE_SESSION）
     * @return 被移除的属性值，如果不存在则返回 null
     */
    Object removeAttribute(String name, int scope);
    
    /**
     * 获取属性名称数组
     * 
     * @param scope 作用域（SCOPE_REQUEST 或 SCOPE_SESSION）
     * @return 属性名称数组
     */
    String[] getAttributeNames(int scope);
    
    /**
     * 注册销毁回调
     * 
     * @param name 属性名称
     * @param callback 销毁回调
     * @param scope 作用域（SCOPE_REQUEST 或 SCOPE_SESSION）
     */
    void registerDestructionCallback(String name, Runnable callback, int scope);
    
    /**
     * 获取会话 ID（仅用于 Session scope）
     * 
     * @return 会话 ID，如果不存在则返回 null
     */
    String getSessionId();
    
    /**
     * 获取会话互斥锁（用于同步访问 Session scope）
     * 
     * @return 会话互斥锁对象
     */
    Object getSessionMutex();
}
