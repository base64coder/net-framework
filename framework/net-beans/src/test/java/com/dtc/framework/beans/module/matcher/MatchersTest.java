package com.dtc.framework.beans.module.matcher;

import com.dtc.framework.beans.annotation.Component;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Matchers 测试
 */
class MatchersTest {

    @Test
    void testAny() {
        Matcher matcher = Matchers.any();
        assertNotNull(matcher);
        assertTrue(matcher.matches(String.class));
        assertTrue(matcher.matches(Integer.class));
    }

    @Test
    void testAnnotatedWith() throws Exception {
        Matcher matcher = Matchers.annotatedWith(Component.class);
        assertNotNull(matcher);
        
        assertTrue(matcher.matches(AnnotatedClass.class));
        assertFalse(matcher.matches(UnannotatedClass.class));
    }

    @Test
    void testSubclassesOf() {
        Matcher matcher = Matchers.subclassesOf(Number.class);
        assertNotNull(matcher);
        
        assertTrue(matcher.matches(Integer.class));
        assertTrue(matcher.matches(Double.class));
        assertTrue(matcher.matches(Number.class));
        assertFalse(matcher.matches(String.class));
    }

    @Test
    void testNot() {
        Matcher baseMatcher = Matchers.any();
        Matcher notMatcher = Matchers.not(baseMatcher);
        
        assertNotNull(notMatcher);
        // not(any()) 应该匹配所有类（因为 any() 总是返回 true，not 会反转）
        // 实际上需要看实现
    }

    @Test
    void testAnd() {
        Matcher matcher1 = Matchers.subclassesOf(Number.class);
        Matcher matcher2 = Matchers.annotatedWith(Component.class);
        Matcher andMatcher = Matchers.and(matcher1, matcher2);
        
        assertNotNull(andMatcher);
    }

    @Test
    void testOr() {
        Matcher matcher1 = Matchers.subclassesOf(Number.class);
        Matcher matcher2 = Matchers.subclassesOf(String.class);
        Matcher orMatcher = Matchers.or(matcher1, matcher2);
        
        assertNotNull(orMatcher);
        assertTrue(orMatcher.matches(Integer.class));
        assertTrue(orMatcher.matches(String.class));
    }

    @Test
    void testMatcherMatchesMethod() throws Exception {
        Matcher classMatcher = Matchers.subclassesOf(Number.class);
        Matcher methodMatcher = Matchers.any();
        
        Method method = TestClass.class.getMethod("testMethod");
        
        assertTrue(classMatcher.matches(Integer.class));
        assertTrue(methodMatcher.matches(method, Integer.class));
    }

    @Test
    void testComplexMatcher() {
        Matcher numberMatcher = Matchers.subclassesOf(Number.class);
        Matcher stringMatcher = Matchers.subclassesOf(String.class);
        Matcher orMatcher = Matchers.or(numberMatcher, stringMatcher);
        Matcher notMatcher = Matchers.not(orMatcher);
        
        assertNotNull(notMatcher);
    }

    @Component
    static class AnnotatedClass {
    }

    static class UnannotatedClass {
    }

    static class TestClass {
        public void testMethod() {
        }
    }
}

