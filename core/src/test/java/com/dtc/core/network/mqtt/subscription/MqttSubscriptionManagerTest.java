package com.dtc.core.network.mqtt.subscription;

import com.dtc.core.network.mqtt.auth.AllowAllMqttAuthorizer;
import com.dtc.core.network.mqtt.message.MqttQoS;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 订阅管理器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttSubscriptionManagerTest {
    
    private MqttSubscriptionManager subscriptionManager;
    
    @BeforeEach
    void setUp() {
        subscriptionManager = new MqttSubscriptionManager(new AllowAllMqttAuthorizer());
    }
    
    @Test
    void testSubscribe() {
        MqttQoS grantedQos = subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        
        assertEquals(MqttQoS.AT_LEAST_ONCE, grantedQos);
        assertEquals(1, subscriptionManager.getClientCount());
        assertEquals(1, subscriptionManager.getSubscriptionCount());
        
        // 验证订阅
        var subscriptions = subscriptionManager.getClientSubscriptions("client1");
        assertEquals(1, subscriptions.size());
        assertEquals("sport/tennis", subscriptions.get(0).getTopicFilter());
    }
    
    @Test
    void testUnsubscribe() {
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        
        boolean removed = subscriptionManager.unsubscribe("client1", "sport/tennis");
        
        assertTrue(removed);
        assertEquals(0, subscriptionManager.getSubscriptionCount());
        assertEquals(0, subscriptionManager.getClientCount());
    }
    
    @Test
    void testUnsubscribeAll() {
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        subscriptionManager.subscribe("client1", "sport/football", MqttQoS.AT_MOST_ONCE);
        
        subscriptionManager.unsubscribeAll("client1");
        
        assertEquals(0, subscriptionManager.getSubscriptionCount());
        assertEquals(0, subscriptionManager.getClientCount());
    }
    
    @Test
    void testFindSubscriptions() {
        subscriptionManager.subscribe("client1", "sport/tennis", MqttQoS.AT_LEAST_ONCE);
        subscriptionManager.subscribe("client2", "sport/+", MqttQoS.AT_MOST_ONCE);
        subscriptionManager.subscribe("client3", "sport/#", MqttQoS.EXACTLY_ONCE);
        
        // 精确匹配
        var matches1 = subscriptionManager.findSubscriptions("sport/tennis");
        assertEquals(3, matches1.size()); // 所有三个订阅都匹配
        
        // 单级通配符匹配
        var matches2 = subscriptionManager.findSubscriptions("sport/football");
        assertEquals(2, matches2.size()); // sport/+ 和 sport/# 匹配
        
        // 多级通配符匹配
        var matches3 = subscriptionManager.findSubscriptions("sport/tennis/player");
        assertEquals(1, matches3.size()); // 只有 sport/# 匹配
    }
}
