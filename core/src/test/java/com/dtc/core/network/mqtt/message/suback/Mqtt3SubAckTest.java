package com.dtc.core.network.mqtt.message.suback;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1/3.1.1 SUBACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt3SubAckTest {
    
    @Test
    void testEncodeDecodeSingleQoS() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(MqttQoS.AT_LEAST_ONCE));
        
        byte[] encoded = subAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3SubAck);
        
        Mqtt3SubAck decodedSubAck = (Mqtt3SubAck) decoded;
        assertEquals(1, decodedSubAck.getPacketIdentifier());
        assertEquals(1, decodedSubAck.getGrantedQosLevels().size());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedSubAck.getGrantedQosLevels().get(0));
    }
    
    @Test
    void testEncodeDecodeMultipleQoS() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(2, Arrays.asList(
            MqttQoS.AT_MOST_ONCE,
            MqttQoS.AT_LEAST_ONCE,
            MqttQoS.EXACTLY_ONCE
        ));
        
        byte[] encoded = subAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3SubAck);
        
        Mqtt3SubAck decodedSubAck = (Mqtt3SubAck) decoded;
        assertEquals(2, decodedSubAck.getPacketIdentifier());
        assertEquals(3, decodedSubAck.getGrantedQosLevels().size());
    }
    
    @Test
    void testFailureReturnCodeRoundTrip() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(MqttQoS.FAILURE));

        byte[] encoded = subAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt3Decoder.decode(buffer);

        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt3SubAck);
        assertEquals(MqttQoS.FAILURE, ((Mqtt3SubAck) decoded).getGrantedQosLevels().get(0));
    }

    @Test
    void testAllQoSLevels() {
        for (MqttQoS qos : MqttQoS.values()) {
            Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(qos));
            
            byte[] encoded = subAck.encode();
            ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
            MqttMessage decoded = Mqtt3Decoder.decode(buffer);
            
            assertNotNull(decoded);
            assertTrue(decoded instanceof Mqtt3SubAck);
            assertEquals(qos, ((Mqtt3SubAck) decoded).getGrantedQosLevels().get(0));
        }
    }
    
    @Test
    void testMessageType() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Collections.emptyList());
        
        assertEquals(MqttMessageType.SUBACK, subAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_3_1_1, subAck.getProtocolVersion());
    }
    
    @Test
    void testFixedHeader() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(MqttQoS.AT_LEAST_ONCE));
        
        assertEquals((byte) 0x90, subAck.getFixedHeaderByte());
        assertEquals(3, subAck.getRemainingLength()); // Packet ID (2) + QoS (1)
    }
    
    @Test
    void testImmutableQoSLevels() {
        Mqtt3SubAck subAck = new Mqtt3SubAck(1, Arrays.asList(MqttQoS.AT_LEAST_ONCE));
        
        // 返回的列表应该是不可变的
        assertThrows(UnsupportedOperationException.class, () -> {
            subAck.getGrantedQosLevels().add(MqttQoS.EXACTLY_ONCE);
        });
    }
}
