package com.dtc.core.network.mqtt.message.mqtt5;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * MQTT 5.0 Properties 测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5PropertiesTest {
    
    private Mqtt5Properties properties;
    
    @BeforeEach
    void setUp() {
        properties = new Mqtt5Properties();
    }
    
    @Test
    void testAddAndGetProperty() {
        Mqtt5Property prop = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600);
        
        properties.addProperty(prop);
        
        assertTrue(properties.hasProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL));
        assertEquals(prop, properties.getProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL));
    }
    
    @Test
    void testMultiplePropertiesSameIdentifier() {
        Mqtt5Property prop1 = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new Mqtt5UserProperty("key1", "value1"));
        Mqtt5Property prop2 = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new Mqtt5UserProperty("key2", "value2"));
        
        properties.addProperty(prop1);
        properties.addProperty(prop2);
        
        assertEquals(2, properties.getProperties(Mqtt5Property.PropertyIdentifier.USER_PROPERTY).size());
        assertEquals(prop1, properties.getProperty(Mqtt5Property.PropertyIdentifier.USER_PROPERTY));
    }
    
    @Test
    void testRemoveProperty() {
        Mqtt5Property prop = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600);
        
        properties.addProperty(prop);
        assertTrue(properties.hasProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL));
        
        properties.removeProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL);
        assertFalse(properties.hasProperty(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL));
    }
    
    @Test
    void testClear() {
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        
        assertFalse(properties.isEmpty());
        assertEquals(2, properties.size());
        
        properties.clear();
        
        assertTrue(properties.isEmpty());
        assertEquals(0, properties.size());
    }
    
    @Test
    void testConvenienceMethods() {
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.MAXIMUM_PACKET_SIZE, 1024 * 1024));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.TOPIC_ALIAS_MAXIMUM, 10));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_METHOD, "SCRAM-SHA-256"));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, "data".getBytes()));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.REASON_STRING, "Error occurred"));
        
        assertEquals(Integer.valueOf(3600), properties.getSessionExpiryInterval());
        assertEquals(Integer.valueOf(65535), properties.getReceiveMaximum());
        assertEquals(Integer.valueOf(1024 * 1024), properties.getMaximumPacketSize());
        assertEquals(Integer.valueOf(10), properties.getTopicAliasMaximum());
        assertEquals("SCRAM-SHA-256", properties.getAuthenticationMethod());
        assertArrayEquals("data".getBytes(), properties.getAuthenticationData());
        assertEquals("Error occurred", properties.getReasonString());
    }
    
    @Test
    void testUserProperties() {
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new Mqtt5UserProperty("device-id", "device-123")));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new Mqtt5UserProperty("location", "building-a")));
        
        var userProps = properties.getUserProperties();
        assertEquals(2, userProps.size());
        assertEquals("device-id", userProps.get(0).getKey());
        assertEquals("location", userProps.get(1).getKey());
    }
    
    @Test
    void testGetAllProperties() {
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.RECEIVE_MAXIMUM, 65535));
        properties.addProperty(new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.USER_PROPERTY,
            new Mqtt5UserProperty("key", "value")));
        
        var allProps = properties.getAllProperties();
        assertEquals(3, allProps.size());
    }
}
