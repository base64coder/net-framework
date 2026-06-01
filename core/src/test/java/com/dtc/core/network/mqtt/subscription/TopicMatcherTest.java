package com.dtc.core.network.mqtt.subscription;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MQTT 主题匹配器测试
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
class TopicMatcherTest {
    
    @Test
    void testExactMatch() {
        assertTrue(TopicMatcher.matches("sport/tennis/player", "sport/tennis/player"));
        assertFalse(TopicMatcher.matches("sport/tennis/player", "sport/tennis/players"));
    }
    
    @Test
    void testSingleLevelWildcard() {
        // + 匹配单个级别
        assertTrue(TopicMatcher.matches("sport/+/player", "sport/tennis/player"));
        assertTrue(TopicMatcher.matches("sport/+/player", "sport/football/player"));
        assertFalse(TopicMatcher.matches("sport/+/player", "sport/tennis/player/ranking"));
        assertFalse(TopicMatcher.matches("sport/+/player", "sport/player"));
    }
    
    @Test
    void testMultiLevelWildcard() {
        // # 匹配零个或多个级别
        assertTrue(TopicMatcher.matches("sport/#", "sport/tennis/player"));
        assertTrue(TopicMatcher.matches("sport/#", "sport/tennis/player/ranking"));
        assertTrue(TopicMatcher.matches("sport/#", "sport"));
        assertTrue(TopicMatcher.matches("#", "sport/tennis/player"));
        assertTrue(TopicMatcher.matches("#", ""));
    }
    
    @Test
    void testInvalidTopicFilter() {
        assertFalse(TopicMatcher.isValidTopicFilter(""));
        assertFalse(TopicMatcher.isValidTopicFilter("sport/tennis#/player")); // # 不能与其他字符混合
        assertFalse(TopicMatcher.isValidTopicFilter("sport/tennis+/player")); // + 不能与其他字符混合
        assertFalse(TopicMatcher.isValidTopicFilter("sport/#/player")); // # 必须是最后一个级别
    }
    
    @Test
    void testInvalidTopicName() {
        assertFalse(TopicMatcher.isValidTopicName(""));
        assertFalse(TopicMatcher.isValidTopicName("sport/tennis+"));
        assertFalse(TopicMatcher.isValidTopicName("sport/tennis#"));
    }

    @Test
    void rejectsReservedDollarFilters() {
        assertTrue(TopicMatcher.isReservedForServer("$SYS/broker"));
        assertFalse(TopicMatcher.isClientSubscriptionAllowed("$SYS/broker"));
        assertTrue(TopicMatcher.isClientSubscriptionAllowed("game/events"));
    }
}
