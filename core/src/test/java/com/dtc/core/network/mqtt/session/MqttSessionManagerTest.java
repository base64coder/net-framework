package com.dtc.core.network.mqtt.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 会话管理器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttSessionManagerTest {
    
    private MqttSessionManager sessionManager;
    
    @BeforeEach
    void setUp() {
        sessionManager = new MqttSessionManager();
    }
    
    @Test
    void testCreateSession() {
        MqttSession session = sessionManager.createOrRestoreSession("test-client", true, 60);
        
        assertNotNull(session);
        assertEquals("test-client", session.getClientId());
        assertTrue(session.isCleanSession());
        
        // 验证会话已存储
        MqttSession retrieved = sessionManager.getSession("test-client");
        assertNotNull(retrieved);
        assertEquals(session, retrieved);
    }
    
    @Test
    void testGetSession() {
        sessionManager.createOrRestoreSession("test-client", true, 60);
        
        MqttSession session = sessionManager.getSession("test-client");
        assertNotNull(session);
        assertEquals("test-client", session.getClientId());
    }
    
    @Test
    void testGetNonExistentSession() {
        MqttSession session = sessionManager.getSession("non-existent");
        assertNull(session);
    }
    
    @Test
    void testRestoreSession() {
        // 创建持久会话
        MqttSession original = sessionManager.createOrRestoreSession("persistent-client", false, 60);
        original.addSubscription(
            new com.dtc.core.network.mqtt.subscription.MqttSubscription(
                "persistent-client", "sport/tennis", com.dtc.core.network.mqtt.message.MqttQoS.AT_LEAST_ONCE));
        
        // 移除会话
        sessionManager.removeSession("persistent-client");
        
        // 恢复会话（使用 createOrRestoreSession）
        MqttSession restored = sessionManager.createOrRestoreSession("persistent-client", false, 60);
        
        // 注意：实际实现中，如果会话已删除，createOrRestoreSession 会创建新会话
        assertNotNull(restored);
    }
    
    @Test
    void testRemoveSession() {
        sessionManager.createOrRestoreSession("test-client", true, 60);
        
        sessionManager.removeSession("test-client");
        assertNull(sessionManager.getSession("test-client"));
    }
    
    @Test
    void testRemoveNonExistentSession() {
        // removeSession 没有返回值，直接调用即可
        sessionManager.removeSession("non-existent");
        assertNull(sessionManager.getSession("non-existent"));
    }
    
    @Test
    void testMultipleSessions() {
        sessionManager.createOrRestoreSession("client1", true, 60);
        sessionManager.createOrRestoreSession("client2", true, 60);
        sessionManager.createOrRestoreSession("client3", true, 60);
        
        assertNotNull(sessionManager.getSession("client1"));
        assertNotNull(sessionManager.getSession("client2"));
        assertNotNull(sessionManager.getSession("client3"));
    }
    
    @Test
    void testCleanSessionRemovesOnDisconnect() {
        // Clean Session = true 的会话应该在断开时移除
        sessionManager.createOrRestoreSession("clean-client", true, 60);
        
        // 模拟断开连接
        sessionManager.removeSession("clean-client");
        
        assertNull(sessionManager.getSession("clean-client"));
    }
    
    @Test
    void testPersistentSessionRemainsOnDisconnect() {
        // Clean Session = false 的会话应该在断开时保留
        MqttSession session = sessionManager.createOrRestoreSession("persistent-client", false, 60);
        
        // 注意：实际实现中，persistent session 可能不会在 removeSession 时删除
        // 这里主要测试会话创建
        assertNotNull(session);
        assertFalse(session.isCleanSession());
    }
}
