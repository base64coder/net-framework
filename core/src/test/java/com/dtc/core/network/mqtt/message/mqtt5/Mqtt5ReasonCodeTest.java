package com.dtc.core.network.mqtt.message.mqtt5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * MQTT 5.0 Reason Code 测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5ReasonCodeTest {
    
    @Test
    void testSuccessCodes() {
        assertTrue(Mqtt5ReasonCode.SUCCESS.isSuccess());
        assertTrue(Mqtt5ReasonCode.GRANTED_QOS_0.isSuccess());
        assertTrue(Mqtt5ReasonCode.GRANTED_QOS_1.isSuccess());
        assertTrue(Mqtt5ReasonCode.GRANTED_QOS_2.isSuccess());
        assertTrue(Mqtt5ReasonCode.NORMAL_DISCONNECTION.isSuccess());
    }
    
    @Test
    void testErrorCodes() {
        assertTrue(Mqtt5ReasonCode.UNSPECIFIED_ERROR.isError());
        assertTrue(Mqtt5ReasonCode.MALFORMED_PACKET.isError());
        assertTrue(Mqtt5ReasonCode.PROTOCOL_ERROR.isError());
        assertTrue(Mqtt5ReasonCode.NOT_AUTHORIZED.isError());
    }
    
    @Test
    void testFromValue() {
        for (Mqtt5ReasonCode code : Mqtt5ReasonCode.values()) {
            Mqtt5ReasonCode fromValue = Mqtt5ReasonCode.fromValue(code.getValue());
            assertEquals(code, fromValue);
        }
    }
    
    @Test
    void testInvalidReasonCode() {
        assertNull(Mqtt5ReasonCode.fromValue(0xFF + 1));
        assertNull(Mqtt5ReasonCode.fromValue(-1));
    }
    
    @Test
    void testAllReasonCodeValues() {
        // 验证所有原因码的值都在有效范围内
        for (Mqtt5ReasonCode code : Mqtt5ReasonCode.values()) {
            int value = code.getValue();
            assertTrue(value >= 0 && value <= 0xFF, 
                "Reason code value out of range: " + code + " = " + value);
        }
    }
}
