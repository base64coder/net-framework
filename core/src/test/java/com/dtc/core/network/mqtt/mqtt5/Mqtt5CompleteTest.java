package com.dtc.core.network.mqtt.mqtt5;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.Mqtt5Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.auth.Mqtt5Auth;
import com.dtc.core.network.mqtt.message.connect.Mqtt5Connect;
import com.dtc.core.network.mqtt.message.disconnect.Mqtt5Disconnect;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Properties;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5Property;
import com.dtc.core.network.mqtt.message.mqtt5.Mqtt5ReasonCode;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubComp;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt5PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt5Publish;
import com.dtc.core.network.mqtt.message.suback.Mqtt5SubAck;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt5Subscribe;
import com.dtc.core.network.mqtt.message.unsuback.Mqtt5UnsubAck;
import com.dtc.core.network.mqtt.message.unsubscribe.Mqtt5Unsubscribe;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * MQTT 5.0 完整功能测试
 * 
 * 测试所有 MQTT 5.0 消息类型的编解码
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5CompleteTest {
    
    @Test
    void testConnectRoundTrip() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        
        Mqtt5Connect connect = new Mqtt5Connect(
            "test-client-5.0",
            60,
            true,
            "username",
            "password".getBytes(),
            null,
            properties
        );
        
        byte[] encoded = connect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Connect);
        
        Mqtt5Connect decodedConnect = (Mqtt5Connect) decoded;
        assertEquals("test-client-5.0", decodedConnect.getClientIdentifier());
        assertEquals(60, decodedConnect.getKeepAlive());
        assertTrue(decodedConnect.isCleanStart());
        assertEquals("username", decodedConnect.getUsername());
        assertArrayEquals("password".getBytes(), decodedConnect.getPassword());
        assertEquals(MqttProtocolVersion.MQTT_5_0, decodedConnect.getProtocolVersion());
    }
    
    @Test
    void testPublishWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json"));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MESSAGE_EXPIRY_INTERVAL, 3600));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "test/topic/5.0",
            "{\"message\":\"Hello MQTT 5.0\"}".getBytes(),
            MqttQoS.AT_LEAST_ONCE,
            false,
            false,
            1,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        assertEquals("test/topic/5.0", decodedPublish.getTopic());
        assertEquals(MqttQoS.AT_LEAST_ONCE, decodedPublish.getQos());
        assertEquals(1, decodedPublish.getPacketIdentifier());
        assertEquals("application/json", 
            decodedPublish.getProperties().getProperty(
                Mqtt5Property.PropertyIdentifier.CONTENT_TYPE).getStringValue());
    }
    
    @Test
    void testQoS2Flow() {
        // PUBREC
        Mqtt5Properties pubRecProps = new Mqtt5Properties();
        Mqtt5PubRec pubRec = new Mqtt5PubRec(1, Mqtt5ReasonCode.SUCCESS, pubRecProps);
        
        byte[] encoded = pubRec.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubRec);
        assertEquals(1, ((Mqtt5PubRec) decoded).getPacketIdentifier());
        
        // PUBREL
        Mqtt5Properties pubRelProps = new Mqtt5Properties();
        Mqtt5PubRel pubRel = new Mqtt5PubRel(1, Mqtt5ReasonCode.SUCCESS, pubRelProps);
        
        encoded = pubRel.encode();
        buffer = Unpooled.wrappedBuffer(encoded);
        decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubRel);
        assertEquals(1, ((Mqtt5PubRel) decoded).getPacketIdentifier());
        
        // PUBCOMP
        Mqtt5Properties pubCompProps = new Mqtt5Properties();
        Mqtt5PubComp pubComp = new Mqtt5PubComp(1, Mqtt5ReasonCode.SUCCESS, pubCompProps);
        
        encoded = pubComp.encode();
        buffer = Unpooled.wrappedBuffer(encoded);
        decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5PubComp);
        assertEquals(1, ((Mqtt5PubComp) decoded).getPacketIdentifier());
    }
    
    @Test
    void testSubscribeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Subscribe subscribe = new Mqtt5Subscribe(
            1,
            Arrays.asList(
                new Mqtt5Subscribe.SubscriptionRequest("sport/tennis", MqttQoS.AT_LEAST_ONCE),
                new Mqtt5Subscribe.SubscriptionRequest("sport/football", MqttQoS.EXACTLY_ONCE)
            ),
            properties
        );
        
        byte[] encoded = subscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Subscribe);
        
        Mqtt5Subscribe decodedSubscribe = (Mqtt5Subscribe) decoded;
        assertEquals(1, decodedSubscribe.getPacketIdentifier());
        assertEquals(2, decodedSubscribe.getSubscriptions().size());
    }
    
    @Test
    void testSubAckWithReasonCodes() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5SubAck subAck = new Mqtt5SubAck(
            1,
            Arrays.asList(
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
        
        Mqtt5SubAck decodedSubAck = (Mqtt5SubAck) decoded;
        assertEquals(1, decodedSubAck.getPacketIdentifier());
        assertEquals(2, decodedSubAck.getReasonCodes().size());
        assertEquals(Mqtt5ReasonCode.GRANTED_QOS_1, decodedSubAck.getReasonCodes().get(0));
        assertEquals(Mqtt5ReasonCode.GRANTED_QOS_2, decodedSubAck.getReasonCodes().get(1));
    }
    
    @Test
    void testUnsubscribeWithProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5Unsubscribe unsubscribe = new Mqtt5Unsubscribe(
            1,
            Arrays.asList("sport/tennis", "sport/football"),
            properties
        );
        
        byte[] encoded = unsubscribe.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Unsubscribe);
        
        Mqtt5Unsubscribe decodedUnsubscribe = (Mqtt5Unsubscribe) decoded;
        assertEquals(1, decodedUnsubscribe.getPacketIdentifier());
        assertEquals(2, decodedUnsubscribe.getTopicFilters().size());
    }
    
    @Test
    void testUnsubAckWithReasonCodes() {
        Mqtt5Properties properties = new Mqtt5Properties();
        
        Mqtt5UnsubAck unsubAck = new Mqtt5UnsubAck(
            1,
            Arrays.asList(
                Mqtt5ReasonCode.SUCCESS,
                Mqtt5ReasonCode.NO_SUBSCRIPTION_EXISTED
            ),
            properties
        );
        
        byte[] encoded = unsubAck.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5UnsubAck);
        
        Mqtt5UnsubAck decodedUnsubAck = (Mqtt5UnsubAck) decoded;
        assertEquals(1, decodedUnsubAck.getPacketIdentifier());
        assertEquals(2, decodedUnsubAck.getReasonCodes().size());
    }
    
    @Test
    void testDisconnectWithReasonString() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Normal shutdown"));
        
        Mqtt5Disconnect disconnect = new Mqtt5Disconnect(
            Mqtt5ReasonCode.NORMAL_DISCONNECTION,
            properties
        );
        
        byte[] encoded = disconnect.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Disconnect);
        
        Mqtt5Disconnect decodedDisconnect = (Mqtt5Disconnect) decoded;
        assertEquals(Mqtt5ReasonCode.NORMAL_DISCONNECTION, decodedDisconnect.getReasonCode());
        assertEquals("Normal shutdown", decodedDisconnect.getProperties().getReasonString());
    }
    
    @Test
    void testAuthMessage() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_METHOD, "SCRAM-SHA-256"));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, "auth-data".getBytes()));
        
        Mqtt5Auth auth = new Mqtt5Auth(
            Mqtt5ReasonCode.CONTINUE_AUTHENTICATION,
            properties
        );
        
        byte[] encoded = auth.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Auth);
        
        Mqtt5Auth decodedAuth = (Mqtt5Auth) decoded;
        assertEquals(Mqtt5ReasonCode.CONTINUE_AUTHENTICATION, decodedAuth.getReasonCode());
        assertEquals("SCRAM-SHA-256", decodedAuth.getProperties().getAuthenticationMethod());
    }
    
    @Test
    void testUserProperties() {
        Mqtt5Properties properties = new Mqtt5Properties();
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty("key1", "value1")));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new com.dtc.core.network.mqtt.message.mqtt5.Mqtt5UserProperty("key2", "value2")));
        
        Mqtt5Publish publish = new Mqtt5Publish(
            "test/topic",
            "payload".getBytes(),
            MqttQoS.AT_MOST_ONCE,
            false,
            false,
            0,
            properties
        );
        
        byte[] encoded = publish.encode();
        ByteBuf buffer = Unpooled.wrappedBuffer(encoded);
        MqttMessage decoded = Mqtt5Decoder.decode(buffer);
        
        assertNotNull(decoded);
        assertTrue(decoded instanceof Mqtt5Publish);
        
        Mqtt5Publish decodedPublish = (Mqtt5Publish) decoded;
        var userProps = decodedPublish.getProperties().getUserProperties();
        assertEquals(2, userProps.size());
    }
}
