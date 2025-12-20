package com.dtc.core.network.mqtt.message.unsuback;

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
 * MQTT 5.0 UNSUBACK 消息测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5UnsubAckTest {
    
    @Test
    void testEncodeDecode() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5UnsubAck unsubAck = new Mqtt5UnsubAck(
            1,
            Arrays.asList(Mqtt5ReasonCode.SUCCESS),
            properties
        );
        
        byte[] encoded = unsubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5UnsubAck);
        
        Mqtt5UnsubAck decodedUnsubAck = (Mqtt5UnsubAck) decoded;
        assertEquals(1, decodedUnsubAck.getPacketIdentifier());
        assertEquals(1, decodedUnsubAck.getReasonCodes().size());
        assertEquals(Mqtt5ReasonCode.SUCCESS, decodedUnsubAck.getReasonCodes().get(0));
    }
    
    @Test
    void testMessageType() {
        Mqtt5Properties properties = new Mqtt5Properties();
        Mqtt5UnsubAck unsubAck = new Mqtt5UnsubAck(1, Arrays.asList(Mqtt5ReasonCode.SUCCESS), properties);
        
        assertEquals(MqttMessageType.UNSUBACK, unsubAck.getMessageType());
        assertEquals(MqttProtocolVersion.MQTT_5_0, unsubAck.getProtocolVersion());
    }
}
