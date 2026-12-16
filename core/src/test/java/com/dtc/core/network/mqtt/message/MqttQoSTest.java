package com.dtc.core.network.mqtt.message;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT QoS 测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttQoSTest {
    
    @Test
    void testAllQoSLevels() {
        assertEquals(4, MqttQoS.values().length);
        
        assertNotNull(MqttQoS.AT_MOST_ONCE);
        assertNotNull(MqttQoS.AT_LEAST_ONCE);
        assertNotNull(MqttQoS.EXACTLY_ONCE);
    }
    
    @Test
    void testQoSValues() {
        assertEquals(0, MqttQoS.AT_MOST_ONCE.getValue());
        assertEquals(1, MqttQoS.AT_LEAST_ONCE.getValue());
        assertEquals(2, MqttQoS.EXACTLY_ONCE.getValue());
        assertEquals(128, MqttQoS.FAILURE.getValue());
    }
    
    @Test
    void testFromValue() {
        assertEquals(MqttQoS.AT_MOST_ONCE, MqttQoS.fromValue(0));
        assertEquals(MqttQoS.AT_LEAST_ONCE, MqttQoS.fromValue(1));
        assertEquals(MqttQoS.EXACTLY_ONCE, MqttQoS.fromValue(2));
    }
    
    @Test
    void testInvalidQoSValue() {
        assertThrows(IllegalArgumentException.class, () -> {
            MqttQoS.fromValue(3);
        });
        
        assertThrows(IllegalArgumentException.class, () -> {
            MqttQoS.fromValue(-1);
        });
    }
    
    @Test
    void testCompareQoS() {
        assertTrue(MqttQoS.AT_MOST_ONCE.compareTo(MqttQoS.AT_LEAST_ONCE) < 0);
        assertTrue(MqttQoS.AT_LEAST_ONCE.compareTo(MqttQoS.EXACTLY_ONCE) < 0);
        assertTrue(MqttQoS.AT_MOST_ONCE.compareTo(MqttQoS.EXACTLY_ONCE) < 0);
    }
}
