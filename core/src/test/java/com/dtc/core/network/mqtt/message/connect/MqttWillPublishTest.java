package com.dtc.core.network.mqtt.message.connect;

import com.dtc.core.network.mqtt.message.MqttQoS;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT Will Publish 测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttWillPublishTest {
    
    @Test
    void testCreateWillPublish() {
        MqttWillPublish will = new MqttWillPublish(
            "will/topic",
            "will message".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            true
        );
        
        assertEquals("will/topic", will.getTopic());
        assertArrayEquals("will message".getBytes(), will.getPayload());
        assertEquals(MqttQoS.AT_LEAST_ONCE, will.getQos());
        assertTrue(will.isRetain());
    }
    
    @Test
    void testWillPublishWithDifferentQoS() {
        for (MqttQoS qos : MqttQoS.values()) {
            MqttWillPublish will = new MqttWillPublish(
                "will/topic",
                "message".getBytes(),
                qos,
                false
            );
            
            assertEquals(qos, will.getQos());
        }
    }
    
    @Test
    void testWillPublishWithEmptyPayload() {
        MqttWillPublish will = new MqttWillPublish(
            "will/topic",
            new byte[0],
            MqttQoS.AT_MOST_ONCE,
            false
        );
        
        assertEquals(0, will.getPayload().length);
    }
    
    @Test
    void testWillPublishRetainFlag() {
        MqttWillPublish will1 = new MqttWillPublish(
            "will/topic", "message".getBytes(), MqttQoS.AT_MOST_ONCE, true);
        assertTrue(will1.isRetain());
        
        MqttWillPublish will2 = new MqttWillPublish(
            "will/topic", "message".getBytes(), MqttQoS.AT_MOST_ONCE, false);
        assertFalse(will2.isRetain());
    }
}
