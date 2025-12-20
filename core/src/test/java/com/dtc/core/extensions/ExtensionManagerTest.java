package com.dtc.core.extensions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ExtensionManager 测试
 */
class ExtensionManagerTest {

    private ExtensionManager extensionManager;

    @Mock
    private NetworkExtension extension1;

    @Mock
    private NetworkExtension extension2;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        extensionManager = new ExtensionManager();
        
        when(extension1.getVersion()).thenReturn("1.0.0");
        when(extension2.getVersion()).thenReturn("2.0.0");
    }

    @Test
    void testRegisterExtension() {
        extensionManager.registerExtension(extension1, "ext1");
        
        NetworkExtension retrieved = extensionManager.getExtension("ext1");
        assertNotNull(retrieved);
        assertSame(extension1, retrieved);
    }

    @Test
    void testRegisterExtensionWithNullExtension() {
        assertThrows(IllegalArgumentException.class, () -> {
            extensionManager.registerExtension(null, "ext1");
        });
    }

    @Test
    void testRegisterExtensionWithNullId() {
        assertThrows(IllegalArgumentException.class, () -> {
            extensionManager.registerExtension(extension1, null);
        });
    }

    @Test
    void testRegisterExtensionWithEmptyId() {
        assertThrows(IllegalArgumentException.class, () -> {
            extensionManager.registerExtension(extension1, "");
        });
    }

    @Test
    void testUnregisterExtension() {
        extensionManager.registerExtension(extension1, "ext1");
        extensionManager.unregisterExtension("ext1");
        
        assertNull(extensionManager.getExtension("ext1"));
    }

    @Test
    void testGetAllExtensions() {
        extensionManager.registerExtension(extension1, "ext1");
        extensionManager.registerExtension(extension2, "ext2");
        
        Map<String, NetworkExtension> all = extensionManager.getAllExtensions();
        
        assertEquals(2, all.size());
        assertTrue(all.containsKey("ext1"));
        assertTrue(all.containsKey("ext2"));
    }

    @Test
    void testGetAllExtensionsReturnsCopy() {
        extensionManager.registerExtension(extension1, "ext1");
        
        Map<String, NetworkExtension> all1 = extensionManager.getAllExtensions();
        Map<String, NetworkExtension> all2 = extensionManager.getAllExtensions();
        
        // 应该返回不同的实例
        assertNotSame(all1, all2);
    }

    @Test
    void testRegisterExtensionReplacesExisting() {
        extensionManager.registerExtension(extension1, "ext1");
        extensionManager.registerExtension(extension2, "ext1");
        
        NetworkExtension retrieved = extensionManager.getExtension("ext1");
        assertSame(extension2, retrieved);
    }
}

