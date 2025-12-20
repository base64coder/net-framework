package com.dtc.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AuthorizationService 测试
 */
class AuthorizationServiceTest {

    private AuthorizationService authorizationService;

    @BeforeEach
    void setUp() {
        authorizationService = new AuthorizationService();
    }

    @Test
    void testHasPermission() {
        boolean result = authorizationService.hasPermission("user1", "resource1", "read");
        assertTrue(result);
    }

    @Test
    void testCanAccess() {
        boolean result = authorizationService.canAccess("user1", "resource1");
        assertTrue(result);
    }

    @Test
    void testHasPermissionWithDifferentResources() {
        boolean result1 = authorizationService.hasPermission("user1", "resource1", "read");
        boolean result2 = authorizationService.hasPermission("user1", "resource2", "write");
        
        assertTrue(result1);
        assertTrue(result2);
    }

    @Test
    void testCanAccessWithDifferentUsers() {
        boolean result1 = authorizationService.canAccess("user1", "resource1");
        boolean result2 = authorizationService.canAccess("user2", "resource2");
        
        assertTrue(result1);
        assertTrue(result2);
    }
}

