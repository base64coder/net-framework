package com.dtc.framework.web.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AntPathMatcher 测试
 */
class AntPathMatcherTest {

    private AntPathMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new AntPathMatcher();
    }

    @Test
    void testMatchExactPath() {
        assertTrue(matcher.match("/users", "/users"));
        assertFalse(matcher.match("/users", "/user"));
    }

    @Test
    void testMatchWithWildcard() {
        assertTrue(matcher.match("/users/*", "/users/123"));
        assertTrue(matcher.match("/users/*", "/users/abc"));
        assertFalse(matcher.match("/users/*", "/users/123/details"));
    }

    @Test
    void testMatchWithVariable() {
        assertTrue(matcher.match("/users/{id}", "/users/123"));
        assertTrue(matcher.match("/users/{id}", "/users/abc"));
    }

    @Test
    void testMatchWithMultipleVariables() {
        assertTrue(matcher.match("/users/{userId}/posts/{postId}", "/users/123/posts/456"));
    }

    @Test
    void testExtractUriTemplateVariables() {
        Map<String, String> vars = matcher.extractUriTemplateVariables("/users/{id}", "/users/123");
        
        assertEquals(1, vars.size());
        assertEquals("123", vars.get("id"));
    }

    @Test
    void testExtractMultipleVariables() {
        Map<String, String> vars = matcher.extractUriTemplateVariables(
            "/users/{userId}/posts/{postId}", 
            "/users/123/posts/456"
        );
        
        assertEquals(2, vars.size());
        assertEquals("123", vars.get("userId"));
        assertEquals("456", vars.get("postId"));
    }

    @Test
    void testExtractVariablesNoMatch() {
        Map<String, String> vars = matcher.extractUriTemplateVariables("/users/{id}", "/posts/123");
        
        assertTrue(vars.isEmpty());
    }

    @Test
    void testMatchWithQuestionMark() {
        assertTrue(matcher.match("/users/?", "/users/1"));
        assertTrue(matcher.match("/users/?", "/users/a"));
    }

    @Test
    void testMatchComplexPattern() {
        assertTrue(matcher.match("/api/v{version}/users/{id}", "/api/v1/users/123"));
        
        Map<String, String> vars = matcher.extractUriTemplateVariables(
            "/api/v{version}/users/{id}", 
            "/api/v1/users/123"
        );
        
        assertEquals(2, vars.size());
        assertEquals("1", vars.get("version"));
        assertEquals("123", vars.get("id"));
    }
}

