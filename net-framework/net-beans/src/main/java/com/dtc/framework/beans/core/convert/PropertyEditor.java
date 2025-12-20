package com.dtc.framework.beans.core.convert;

import com.dtc.api.annotations.Nullable;

import java.beans.PropertyChangeListener;

/**
 * 属性编辑器接口
 * 用于将字符串转换为对象属性值
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface PropertyEditor {
    
    /**
     * 设置属性的值
     * 
     * @param value 属性值
     */
    void setValue(@Nullable Object value);
    
    /**
     * 获取属性的值
     * 
     * @return 属性值
     */
    @Nullable Object getValue();
    
    /**
     * 判断属性值是否可编辑
     * 
     * @return 如果可编辑返回 true
     */
    boolean isPaintable();
    
    /**
     * 绘制属性值
     * 
     * @param gfx 图形上下文
     * @param box 绘制区域
     */
    default void paintValue(java.awt.Graphics gfx, java.awt.Rectangle box) {
        // 默认实现为空
    }
    
    /**
     * 获取 Java 初始化字符串
     * 
     * @return Java 初始化字符串
     */
    @Nullable String getJavaInitializationString();
    
    /**
     * 将属性值作为文本获取
     * 
     * @return 文本表示
     */
    @Nullable String getAsText();
    
    /**
     * 将文本设置为属性值
     * 
     * @param text 文本
     * @throws IllegalArgumentException 如果文本格式不正确
     */
    void setAsText(@Nullable String text) throws IllegalArgumentException;
    
    /**
     * 获取标签数组
     * 
     * @return 标签数组
     */
    @Nullable String[] getTags();
    
    /**
     * 获取自定义编辑器组件
     * 
     * @return 自定义编辑器组件
     */
    @Nullable java.awt.Component getCustomEditor();
    
    /**
     * 判断是否支持自定义编辑器
     * 
     * @return 如果支持返回 true
     */
    boolean supportsCustomEditor();
    
    /**
     * 添加属性更改监听器
     * 
     * @param listener 监听器
     */
    void addPropertyChangeListener(PropertyChangeListener listener);
    
    /**
     * 移除属性更改监听器
     * 
     * @param listener 监听器
     */
    void removePropertyChangeListener(PropertyChangeListener listener);
}

