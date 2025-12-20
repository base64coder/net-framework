package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ClassPathResource 测试
 */
class ClassPathResourceTest {

    @Test
    void testClassPathResourceExists() {
        // 测试类路径资源（使用当前类的资源）
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        
        assertTrue(resource.exists());
    }

    @Test
    void testClassPathResourceIsReadable() {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        
        assertTrue(resource.isReadable());
    }

    @Test
    void testClassPathResourceGetInputStream() throws IOException {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        
        try (InputStream is = resource.getInputStream()) {
            assertNotNull(is);
            assertTrue(is.available() > 0);
        }
    }

    @Test
    void testClassPathResourceWithClassLoader() {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class", classLoader);
        
        assertTrue(resource.exists());
    }

    @Test
    void testClassPathResourceWithClass() {
        ClassPathResource resource = new ClassPathResource("ClassPathResourceTest.class", ClassPathResourceTest.class);
        
        assertTrue(resource.exists());
    }

    @Test
    void testClassPathResourceNotExists() {
        ClassPathResource resource = new ClassPathResource("nonexistent/resource.txt");
        
        assertFalse(resource.exists());
    }

    @Test
    void testClassPathResourceGetFilename() {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        String filename = resource.getFilename();
        
        assertNotNull(filename);
        assertEquals("ClassPathResourceTest.class", filename);
    }

    @Test
    void testClassPathResourceGetDescription() {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        String description = resource.getDescription();
        
        assertNotNull(description);
        assertTrue(description.contains("class path") || description.contains("classpath"));
    }

    @Test
    void testClassPathResourceContentLength() throws IOException {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        long length = resource.contentLength();
        
        assertTrue(length > 0);
    }

    @Test
    void testClassPathResourceCreateRelative() throws IOException {
        ClassPathResource resource = new ClassPathResource("com/dtc/framework/beans/core/io/");
        Resource relative = resource.createRelative("ClassPathResourceTest.class");
        
        assertNotNull(relative);
        assertTrue(relative.exists());
    }

    @Test
    void testClassPathResourceEquals() {
        ClassPathResource resource1 = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        ClassPathResource resource2 = new ClassPathResource("com/dtc/framework/beans/core/io/ClassPathResourceTest.class");
        
        assertEquals(resource1, resource2);
        assertEquals(resource1.hashCode(), resource2.hashCode());
    }
}

