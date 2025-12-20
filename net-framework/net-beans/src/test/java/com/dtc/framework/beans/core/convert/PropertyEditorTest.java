package com.dtc.framework.beans.core.convert;

import org.junit.jupiter.api.Test;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PropertyEditor 测试
 */
class PropertyEditorTest {

    @Test
    void testPropertyEditorSupport() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        
        // 测试设置和获取值
        editor.setValue("test");
        assertEquals("test", editor.getValue());
        
        // 测试文本转换
        editor.setAsText("hello");
        assertEquals("hello", editor.getAsText());
        assertEquals("hello", editor.getValue());
    }

    @Test
    void testPropertyChangeListener() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        final boolean[] listenerCalled = {false};
        final Object[] oldValue = {null};
        final Object[] newValue = {null};
        
        PropertyChangeListener listener = evt -> {
            listenerCalled[0] = true;
            oldValue[0] = evt.getOldValue();
            newValue[0] = evt.getNewValue();
        };
        
        editor.addPropertyChangeListener(listener);
        editor.setValue("new value");
        
        assertTrue(listenerCalled[0]);
        assertNull(oldValue[0]);
        assertEquals("new value", newValue[0]);
    }

    @Test
    void testRemovePropertyChangeListener() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        final boolean[] listenerCalled = {false};
        
        PropertyChangeListener listener = evt -> listenerCalled[0] = true;
        
        editor.addPropertyChangeListener(listener);
        editor.removePropertyChangeListener(listener);
        editor.setValue("test");
        
        assertFalse(listenerCalled[0]);
    }

    @Test
    void testPropertyEditorMethods() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        
        assertFalse(editor.isPaintable());
        assertNull(editor.getJavaInitializationString());
        assertNull(editor.getTags());
        assertNull(editor.getCustomEditor());
        assertFalse(editor.supportsCustomEditor());
    }

    @Test
    void testNullValue() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        
        editor.setValue(null);
        assertNull(editor.getValue());
        assertNull(editor.getAsText());
    }

    @Test
    void testSetAsTextWithNull() {
        PropertyEditorSupport editor = new PropertyEditorSupport();
        
        editor.setAsText(null);
        assertNull(editor.getValue());
    }
}

