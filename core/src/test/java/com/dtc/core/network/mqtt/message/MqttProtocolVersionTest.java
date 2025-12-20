package com.dtc.core.network.mqtt.message;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 协议版本测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttProtocolVersionTest {
    
    @Test
    void testAllVersions() {
        assertEquals(3, MqttProtocolVersion.values().length);
        
        assertNotNull(MqttProtocolVersion.MQTT_3_1);
        assertNotNull(MqttProtocolVersion.MQTT_3_1_1);
        assertNotNull(MqttProtocolVersion.MQTT_5_0);
    }
    
    @Test
    void testProtocolLevels() {
        assertEquals(3, MqttProtocolVersion.MQTT_3_1.getProtocolLevel());
        assertEquals(4, MqttProtocolVersion.MQTT_3_1_1.getProtocolLevel());
        assertEquals(5, MqttProtocolVersion.MQTT_5_0.getProtocolLevel());
    }
    
    @Test
    void testFromProtocolLevel() {
        assertEquals(MqttProtocolVersion.MQTT_3_1, 
            MqttProtocolVersion.fromProtocolLevel(3));
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, 
            MqttProtocolVersion.fromProtocolLevel(4));
        assertEquals(MqttProtocolVersion.MQTT_5_0, 
            MqttProtocolVersion.fromProtocolLevel(5));
    }
    
    @Test
    void testInvalidProtocolLevel() {
        assertThrows(IllegalArgumentException.class, () -> {
            MqttProtocolVersion.fromProtocolLevel(0);
        });
        
        assertThrows(IllegalArgumentException.class, () -> {
            MqttProtocolVersion.fromProtocolLevel(6);
        });
    }
}
