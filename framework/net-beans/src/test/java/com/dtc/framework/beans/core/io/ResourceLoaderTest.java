package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ResourceLoader 测试
 */
class ResourceLoaderTest {

    @Test
    void testDefaultResourceLoader() {
        DefaultResourceLoader loader = new DefaultResourceLoader();
        
        assertNotNull(loader);
        assertNotNull(loader.getClassLoader());
    }

    @Test
    void testLoadClassPathResource() {
        DefaultResourceLoader loader = new DefaultResourceLoader();
        Resource resource = loader.getResource("classpath:application.properties");
        
        assertNotNull(resource);
        assertTrue(resource instanceof ClassPathResource);
    }

    @Test
    void testLoadFileSystemResource(@TempDir Path tempDir) throws IOException {
        // 创建测试文件
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        DefaultResourceLoader loader = new DefaultResourceLoader();
        Resource resource = loader.getResource(testFile.toAbsolutePath().toString());
        
        assertNotNull(resource);
        assertTrue(resource instanceof FileSystemResource || resource instanceof UrlResource);
    }

    @Test
    void testLoadUrlResource() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        DefaultResourceLoader loader = new DefaultResourceLoader();
        Resource resource = loader.getResource(tempFile.toURI().toURL().toString());
        
        assertNotNull(resource);
        assertTrue(resource instanceof UrlResource);
    }

    @Test
    void testResourceLoaderClassLoader() {
        ClassLoader customClassLoader = Thread.currentThread().getContextClassLoader();
        DefaultResourceLoader loader = new DefaultResourceLoader(customClassLoader);
        
        assertEquals(customClassLoader, loader.getClassLoader());
    }

    @Test
    void testResourceLoaderProtocolResolver() {
        DefaultResourceLoader loader = new DefaultResourceLoader();
        
        // 添加自定义协议解析器
        loader.addProtocolResolver((location, resourceLoader) -> {
            if (location.startsWith("custom:")) {
                return new ClassPathResource(location.substring(7));
            }
            return null;
        });
        
        Resource resource = loader.getResource("custom:application.properties");
        assertNotNull(resource);
    }
}

