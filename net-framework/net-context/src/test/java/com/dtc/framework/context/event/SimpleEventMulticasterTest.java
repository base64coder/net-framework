package com.dtc.framework.context.event;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SimpleEventMulticaster 测试
 */
class SimpleEventMulticasterTest {

    private SimpleEventMulticaster multicaster;
    private boolean eventReceived;

    @BeforeEach
    void setUp() {
        multicaster = new SimpleEventMulticaster();
        eventReceived = false;
    }

    @Test
    void testAddListener() {
        ApplicationListener<ApplicationEvent> listener = event -> eventReceived = true;
        multicaster.addListener(listener);
        
        multicaster.multicastEvent(new TestEvent(this));
        assertTrue(eventReceived);
    }

    @Test
    void testRemoveListener() {
        ApplicationListener<ApplicationEvent> listener = event -> eventReceived = true;
        multicaster.addListener(listener);
        multicaster.removeListener(listener);
        
        multicaster.multicastEvent(new TestEvent(this));
        assertFalse(eventReceived);
    }

    @Test
    void testMulticastEvent() {
        ApplicationListener<ApplicationEvent> listener1 = event -> eventReceived = true;
        ApplicationListener<ApplicationEvent> listener2 = event -> eventReceived = true;
        
        multicaster.addListener(listener1);
        multicaster.addListener(listener2);
        
        multicaster.multicastEvent(new TestEvent(this));
        assertTrue(eventReceived);
    }

    @Test
    void testRemoveAllListeners() {
        ApplicationListener<ApplicationEvent> listener = event -> eventReceived = true;
        multicaster.addListener(listener);
        multicaster.removeAllListeners();
        
        multicaster.multicastEvent(new TestEvent(this));
        assertFalse(eventReceived);
    }

    @Test
    void testMultipleEvents() {
        int[] count = {0};
        ApplicationListener<ApplicationEvent> listener = event -> count[0]++;
        
        multicaster.addListener(listener);
        multicaster.multicastEvent(new TestEvent(this));
        multicaster.multicastEvent(new TestEvent(this));
        
        assertEquals(2, count[0]);
    }

    // 测试用的事件类
    static class TestEvent extends ApplicationEvent {
        public TestEvent(Object source) {
            super(source);
        }
    }
}

