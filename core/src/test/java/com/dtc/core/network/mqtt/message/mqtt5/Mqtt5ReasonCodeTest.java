package com.dtc.core.network.mqtt.message.mqtt5;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
            assertNotNull(fromValue, "fromValue should resolve value for " + code);
            assertEquals(code.getValue(), fromValue.getValue());
        }
        assertEquals(Mqtt5ReasonCode.SUCCESS, Mqtt5ReasonCode.fromConnAckValue(0x00));
        assertEquals(Mqtt5ReasonCode.NORMAL_DISCONNECTION, Mqtt5ReasonCode.fromDisconnectValue(0x00));
        assertEquals(Mqtt5ReasonCode.GRANTED_QOS_0, Mqtt5ReasonCode.fromSubAckValue(0x00));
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
