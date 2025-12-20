package com.dtc.core.network.mqtt.message.connack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1/3.1.1 CONNACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3ConnAckTest {
    
    @Test
    void testEncodeDecodeAccepted() {
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3ConnAck);
        
        Mqtt3ConnAck decodedConnAck = (Mqtt3ConnAck) decoded;
        assertFalse(decodedConnAck.isSessionPresent());
        assertEquals(MqttConnAckReturnCode.ACCEPTED, decodedConnAck.getReturnCode());
    }
    
    @Test
    void testEncodeDecodeWithSessionPresent() {
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            true,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        byte[] encoded = connAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3ConnAck);
        
        Mqtt3ConnAck decodedConnAck = (Mqtt3ConnAck) decoded;
        assertTrue(decodedConnAck.isSessionPresent());
        assertEquals(MqttConnAckReturnCode.ACCEPTED, decodedConnAck.getReturnCode());
    }
    
    @Test
    void testAllReturnCodes() {
        for (MqttConnAckReturnCode returnCode : MqttConnAckReturnCode.values()) {
            Mqtt3ConnAck connAck = new Mqtt3ConnAck(
                MqttProtocolVersion.MQTT_3_1_1,
                false,
                returnCode
            );
            
            byte[] encoded = connAck.encode();
            ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
            MqttMessage decoded = Mqtt3Decoder.decode(buffer);
            
            assertNotNull(decoded);
            assertTrue(decoded instanceof Mqtt3ConnAck);
            assertEquals(returnCode, ((Mqtt3ConnAck) decoded).getReturnCode());
        }
    }
    
    @Test
    void testMessageType() {
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        assertEquals(MqttMessageType.CONNACK, connAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, connAck.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3ConnAck connAck = new Mqtt3ConnAck(
            MqttProtocolVersion.MQTT_3_1_1,
            false,
            MqttConnAckReturnCode.ACCEPTED
        );
        
        assertEquals(0x20, connAck.getFixedHeaderByte());
        assertEquals(2, connAck.getRemainingLength());
    }
    
    @Test
    void testReturnCodeSuccess() {
        assertTrue(MqttConnAckReturnCode.ACCEPTED.isSuccess());
        assertFalse(MqttConnAckReturnCode.REFUSED_UNACCEPTABLE_PROTOCOL_VERSION.isSuccess());
    }
    
    @Test
    void testFromCode() {
        for (MqttConnAckReturnCode code : MqttConnAckReturnCode.values()) {
            MqttConnAckReturnCode fromCode = MqttConnAckReturnCode.fromCode(code.getCode());
            assertEquals(code, fromCode);
        }
    }
    
    @Test
    void testInvalidReturnCode() {
        assertThrows(IllegalArgumentException.class, () -> {
            MqttConnAckReturnCode.fromCode(99);
        });
    }
}
