package com.dtc.core.network.mqtt.session;

import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.subscription.MqttSubscription;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 会话测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttSessionTest {
    
    private MqttSession session;
    
    @BeforeEach
    void setUp() {
        session = new MqttSession("test-client", true, 60);
    }
    
    @Test
    void testCreateSession() {
        assertEquals("test-client", session.getClientId());
        assertTrue(session.isCleanSession());
        assertEquals(60, session.getKeepAlive());
        assertNotNull(session.getSubscriptions());
        assertTrue(session.getSubscriptions().isEmpty());
    }
    
    @Test
    void testAddSubscription() {
        MqttSubscription subscription = new MqttSubscription("test-client", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        session.addSubscription(subscription);
        
        var subscriptions = session.getSubscriptions();
        assertEquals(1, subscriptions.size());
        assertTrue(subscriptions.contains(subscription));
    }
    
    @Test
    void testRemoveSubscription() {
        MqttSubscription subscription = new MqttSubscription("test-client", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        session.addSubscription(subscription);
        
        session.removeSubscription("sport/tennis");
        assertTrue(session.getSubscriptions().isEmpty());
    }
    
    @Test
    void testRemoveNonExistentSubscription() {
        // removeSubscription 没有返回值，直接调用
        session.removeSubscription("non-existent");
        assertTrue(session.getSubscriptions().isEmpty());
    }
    
    @Test
    void testQoS1UnacknowledgedMessages() {
        com.dtc.core.network.mqtt.message.publish.Mqtt3Publish publish = 
            new com.dtc.core.network.mqtt.message.publish.Mqtt3Publish(
                "topic", "payload".getBytes(), MqttQoS.AT_LEAST_ONCE, false, false, 1);
        
        session.addUnacknowledgedQos1Message(1, publish);
        
        assertTrue(session.hasUnacknowledgedMessages());
        
        com.dtc.core.network.mqtt.message.publish.Mqtt3Publish removed = session.removeUnacknowledgedQos1Message(1);
        assertNotNull(removed);
        assertEquals("topic", removed.getTopic());
    }
    
    @Test
    void testQoS2UnacknowledgedMessages() {
        com.dtc.core.network.mqtt.message.publish.Mqtt3Publish publish = 
            new com.dtc.core.network.mqtt.message.publish.Mqtt3Publish(
                "topic", "payload".getBytes(), MqttQoS.EXACTLY_ONCE, false, false, 1);
        
        session.addUnacknowledgedQos2Message(1, publish);
        
        assertTrue(session.hasUnacknowledgedMessages());
        
        com.dtc.core.network.mqtt.message.publish.Mqtt3Publish removed = session.removeUnacknowledgedQos2Message(1);
        assertNotNull(removed);
        assertEquals("topic", removed.getTopic());
    }
    
    @Test
    void testUpdateActivityTime() {
        long initialTime = session.getLastActivityTime();
        
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        session.updateActivityTime();
        assertTrue(session.getLastActivityTime() > initialTime);
    }
    
    @Test
    void testIsExpired() {
        MqttSession expiredSession = new MqttSession("expired-client", true, 1);
        
        // 等待超过 keep-alive 时间
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 测试 isExpired 方法（需要传入 sessionExpiryInterval）
        assertTrue(expiredSession.isExpired(1)); // 1 秒过期
        assertFalse(expiredSession.isExpired(0)); // 永不过期
    }
}
