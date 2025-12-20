package com.dtc.core.network.mqtt.message.suback;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 SUBACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5SubAckTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5SubAck subAck = new Mqtt5SubAck(
            1,
            Arrays.asList(Mqtt5ReasonCode.GRANTED_QOS_1),
            properties
        );
        
        byte[] encoded = subAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5SubAck);
        
        Mqtt5SubAck decodedSubAck = (Mqtt5SubAck) decoded;
        assertEquals(1, decodedSubAck.getPacketIdentifier());
        assertEquals(1, decodedSubAck.getReasonCodes().size());
        assertEquals(Mqtt5ReasonCode.GRANTED_QOS_1, decodedSubAck.getReasonCodes().get(0));
    }
    
    @Test
    void testMultipleReasonCodes() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5SubAck subAck = new Mqtt5SubAck(
            2,
            Arrays.asList(
                Mqtt5ReasonCode.GRANTED_QOS_0,
                Mqtt5ReasonCode.GRANTED_QOS_1,
                Mqtt5ReasonCode.GRANTED_QOS_2
            ),
            properties
        );
        
        byte[] encoded = subAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5SubAck);
        assertEquals(3, ((Mqtt5SubAck) decoded).getReasonCodes().size());
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5SubAck subAck = new Mqtt5SubAck(1, Arrays.asList(Mqtt5ReasonCode.GRANTED_QOS_1), properties);
        
        assertEquals(MqttMessageType.SUBACK, subAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, subAck.getProtocolVersion());
    }
}
