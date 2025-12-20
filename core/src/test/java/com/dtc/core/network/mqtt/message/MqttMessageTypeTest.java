package com.dtc.core.network.mqtt.message;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 消息类型测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class MqttMessageTypeTest {
    
    @Test
    void testAllMessageTypes() {
        // 验证所有消息类型都已定义（包括 RESERVED_ZERO）
        assertEquals(16, MqttMessageType.values().length);
        
        assertNotNull(MqttMessageType.RESERVED_ZERO);
        assertNotNull(MqttMessageType.CONNECT);
        assertNotNull(MqttMessageType.CONNACK);
        assertNotNull(MqttMessageType.PUBLISH);
        assertNotNull(MqttMessageType.PUBACK);
        assertNotNull(MqttMessageType.PUBREC);
        assertNotNull(MqttMessageType.PUBREL);
        assertNotNull(MqttMessageType.PUBCOMP);
        assertNotNull(MqttMessageType.SUBSCRIBE);
        assertNotNull(MqttMessageType.SUBACK);
        assertNotNull(MqttMessageType.UNSUBSCRIBE);
        assertNotNull(MqttMessageType.UNSUBACK);
        assertNotNull(MqttMessageType.PINGREQ);
        assertNotNull(MqttMessageType.PINGRESP);
        assertNotNull(MqttMessageType.DISCONNECT);
        assertNotNull(MqttMessageType.AUTH);
    }
    
    @Test
    void testMessageTypeValues() {
        assertEquals(1, MqttMessageType.CONNECT.getType());
        assertEquals(2, MqttMessageType.CONNACK.getType());
        assertEquals(3, MqttMessageType.PUBLISH.getType());
        assertEquals(4, MqttMessageType.PUBACK.getType());
        assertEquals(5, MqttMessageType.PUBREC.getType());
        assertEquals(6, MqttMessageType.PUBREL.getType());
        assertEquals(7, MqttMessageType.PUBCOMP.getType());
        assertEquals(8, MqttMessageType.SUBSCRIBE.getType());
        assertEquals(9, MqttMessageType.SUBACK.getType());
        assertEquals(10, MqttMessageType.UNSUBSCRIBE.getType());
        assertEquals(11, MqttMessageType.UNSUBACK.getType());
        assertEquals(12, MqttMessageType.PINGREQ.getType());
        assertEquals(13, MqttMessageType.PINGRESP.getType());
        assertEquals(14, MqttMessageType.DISCONNECT.getType());
        assertEquals(15, MqttMessageType.AUTH.getType());
    }
    
    @Test
    void testValueOf() {
        for (MqttMessageType type : MqttMessageType.values()) {
            MqttMessageType fromValue = MqttMessageType.valueOf(type.getType());
            assertEquals(type, fromValue);
        }
    }
    
    @Test
    void testInvalidValue() {
        // valueOf(0) 返回 RESERVED_ZERO，这是有效的
        assertEquals(MqttMessageType.RESERVED_ZERO, MqttMessageType.valueOf(0));
        
        // valueOf(16) 应该抛出异常（超出范围）
        assertThrows(IllegalArgumentException.class, () -> {
            MqttMessageType.valueOf(16);
        });
        
        // valueOf(-1) 应该抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            MqttMessageType.valueOf(-1);
        });
    }
}
