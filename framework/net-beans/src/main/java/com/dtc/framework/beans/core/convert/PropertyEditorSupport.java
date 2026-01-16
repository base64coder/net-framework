package com.dtc.framework.beans.core.convert;

import com.dtc.api.annotations.Nullable;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.List;

/**
 * 属性编辑器支持类
 * 提供 PropertyEditor 接口的便利实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class PropertyEditorSupport implements PropertyEditor {
    
    @Nullable
    private Object value;
    
    private final PropertyChangeSupport propertyChangeSupport = new PropertyChangeSupport(this);
    
    @Override
    public void setValue(@Nullable Object value) {
        Object oldValue = this.value;
        this.value = value;
        firePropertyChange(oldValue, value);
    }
    
    @Override
    @Nullable
    public Object getValue() {
        return this.value;
    }
    
    @Override
    public boolean isPaintable() {
        return false;
    }
    
    @Override
    @Nullable
    public String getJavaInitializationString() {
        if (this.value == null) {
            return null;
        }
        // 对于字符串，返回带引号的字符串字面量
        if (this.value instanceof String) {
            return "\"" + escapeJavaString((String) this.value) + "\"";
        }
        // 对于其他类型，返回 toString()
        return this.value.toString();
    }
    
    /**
     * 转义Java字符串中的特殊字符
     */
    private String escapeJavaString(String str) {
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }
    
    @Override
    @Nullable
    public String getAsText() {
        return (this.value != null ? this.value.toString() : null);
    }
    
    @Override
    public void setAsText(@Nullable String text) throws IllegalArgumentException {
        setValue(text);
    }
    
    @Override
    @Nullable
    public String[] getTags() {
        return null;
    }
    
    @Override
    @Nullable
    public java.awt.Component getCustomEditor() {
        return null;
    }
    
    @Override
    public boolean supportsCustomEditor() {
        return false;
    }
    
    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        this.propertyChangeSupport.addPropertyChangeListener(listener);
    }
    
    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        this.propertyChangeSupport.removePropertyChangeListener(listener);
    }
    
    protected void firePropertyChange(@Nullable Object oldValue, @Nullable Object newValue) {
        this.propertyChangeSupport.firePropertyChange("value", oldValue, newValue);
    }
}

