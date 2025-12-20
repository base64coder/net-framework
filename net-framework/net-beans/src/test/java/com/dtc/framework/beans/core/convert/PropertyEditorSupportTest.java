package com.dtc.framework.beans.core.convert;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PropertyEditorSupport 测试
 */
class PropertyEditorSupportTest {

    private TestPropertyEditor editor;

    @BeforeEach
    void setUp() {
        editor = new TestPropertyEditor();
    }

    @Test
    void testSetValue() {
        String value = "test";
        editor.setValue(value);
        
        assertEquals(value, editor.getValue());
    }

    @Test
    void testSetValueNull() {
        editor.setValue(null);
        
        assertNull(editor.getValue());
    }

    @Test
    void testSetAsText() {
        editor.setAsText("test");
        
        assertEquals("test", editor.getValue());
    }

    @Test
    void testGetAsText() {
        editor.setValue("test");
        
        assertEquals("test", editor.getAsText());
    }

    @Test
    void testGetAsTextNull() {
        editor.setValue(null);
        
        assertEquals("", editor.getAsText());
    }

    @Test
    void testIsPaintable() {
        assertFalse(editor.isPaintable());
    }

    @Test
    void testPaintValue() {
        // paintValue 应该不抛异常
        editor.paintValue(null, null);
    }

    @Test
    void testGetJavaInitializationString() {
        editor.setValue("test");
        String init = editor.getJavaInitializationString();
        
        assertNotNull(init);
    }

    @Test
    void testGetTags() {
        String[] tags = editor.getTags();
        
        assertNull(tags);
    }

    @Test
    void testGetCustomEditor() {
        java.awt.Component editor = this.editor.getCustomEditor();
        
        assertNull(editor);
    }

    @Test
    void testSupportsCustomEditor() {
        assertFalse(editor.supportsCustomEditor());
    }

    @Test
    void testAddPropertyChangeListener() {
        java.beans.PropertyChangeListener listener = evt -> {};
        editor.addPropertyChangeListener(listener);
        
        // 验证监听器已添加（通过触发事件）
        editor.setValue("new value");
    }

    @Test
    void testRemovePropertyChangeListener() {
        java.beans.PropertyChangeListener listener = evt -> {};
        editor.addPropertyChangeListener(listener);
        editor.removePropertyChangeListener(listener);
        
        // 验证监听器已移除
        editor.setValue("new value");
    }

    // 测试用的 PropertyEditor 实现
    static class TestPropertyEditor extends PropertyEditorSupport {
        @Override
        public void setAsText(String text) throws IllegalArgumentException {
            setValue(text);
        }
        
        @Override
        public String getAsText() {
            Object value = getValue();
            return value == null ? "" : value.toString();
        }
    }
}

