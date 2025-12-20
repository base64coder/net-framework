package com.dtc.core.network.mqtt.message.mqtt5;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/**
 * MQTT 5.0 Property 测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class Mqtt5PropertyTest {
    
    @Test
    void testIntProperty() {
        Mqtt5Property prop = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, 3600);
        
        assertEquals(Mqtt5Property.PropertyIdentifier.SESSION_EXPIRY_INTERVAL, prop.getIdentifier());
        assertTrue(prop.isIntValue());
        assertEquals(3600, prop.getIntValue());
        assertFalse(prop.isStringValue());
        assertFalse(prop.isBinaryValue());
    }
    
    @Test
    void testStringProperty() {
        Mqtt5Property prop = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, "application/json");
        
        assertEquals(Mqtt5Property.PropertyIdentifier.CONTENT_TYPE, prop.getIdentifier());
        assertTrue(prop.isStringValue());
        assertEquals("application/json", prop.getStringValue());
        assertFalse(prop.isIntValue());
        assertFalse(prop.isBinaryValue());
    }
    
    @Test
    void testBinaryProperty() {
        byte[] data = "auth-data".getBytes();
        Mqtt5Property prop = new Mqtt5Property(
            Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, data);
        
        assertEquals(Mqtt5Property.PropertyIdentifier.AUTHENTICATION_DATA, prop.getIdentifier());
        assertTrue(prop.isBinaryValue());
        assertArrayEquals(data, prop.getBinaryValue());
        assertFalse(prop.isIntValue());
        assertFalse(prop.isStringValue());
    }
    
    @Test
    void testAllPropertyIdentifiers() {
        for (Mqtt5Property.PropertyIdentifier identifier : Mqtt5Property.PropertyIdentifier.values()) {
            assertNotNull(identifier);
            assertTrue(identifier.getValue() > 0);
            
            Mqtt5Property.PropertyIdentifier fromValue = 
                Mqtt5Property.PropertyIdentifier.fromValue(identifier.getValue());
            assertEquals(identifier, fromValue);
        }
    }
    
    @Test
    void testInvalidPropertyIdentifier() {
        assertNull(Mqtt5Property.PropertyIdentifier.fromValue(999));
    }
    
    @Test
    void testUserProperty() {
        Mqtt5UserProperty userProp = new Mqtt5UserProperty("key", "value");
        
        assertEquals("key", userProp.getKey());
        assertEquals("value", userProp.getValue());
        assertEquals("key=value", userProp.toString());
    }
    
    @Test
    void testUserPropertyEquals() {
        Mqtt5UserProperty prop1 = new Mqtt5UserProperty("key", "value");
        Mqtt5UserProperty prop2 = new Mqtt5UserProperty("key", "value");
        Mqtt5UserProperty prop3 = new Mqtt5UserProperty("key", "different");
        
        assertEquals(prop1, prop2);
        assertNotEquals(prop1, prop3);
        assertEquals(prop1.hashCode(), prop2.hashCode());
    }
}
