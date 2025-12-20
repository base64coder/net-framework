package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Resource 接口测试
 */
class ResourceTest {

    @Test
    void testClassPathResource() throws IOException {
        // 测试类路径资源
        ClassPathResource resource = new ClassPathResource("application.properties");
        
        // 如果资源存在，测试基本功能
        if (resource.exists()) {
            assertTrue(resource.isReadable());
            assertNotNull(resource.getInputStream());
            assertNotNull(resource.getURL());
            assertNotNull(resource.getURI());
            assertNotNull(resource.getDescription());
        }
    }

    @Test
    void testFileSystemResource(@TempDir Path tempDir) throws IOException {
        // 创建测试文件
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "Hello World".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
        assertTrue(resource.isFile());
        assertEquals("test.txt", resource.getFilename());
        assertEquals("Hello World", new String(resource.getContentAsByteArray()).trim());
        assertEquals("Hello World", resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).trim());
        assertTrue(resource.contentLength() > 0);
        assertTrue(resource.lastModified() > 0);
    }

    @Test
    void testFileSystemResourceWithPath(@TempDir Path tempDir) throws IOException {
        // 使用 Path 创建资源
        Path testFile = tempDir.resolve("test2.txt");
        Files.write(testFile, "Test Content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile);
        
        assertTrue(resource.exists());
        assertEquals(testFile.toFile(), resource.getFile());
        assertEquals(testFile, resource.getFilePath());
    }

    @Test
    void testUrlResource() throws IOException {
        // 测试 URL 资源（使用 file:// 协议）
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        java.io.FileWriter writer = new java.io.FileWriter(tempFile);
        writer.write("URL Resource Test");
        writer.close();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
        assertEquals("URL Resource Test", resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).trim());
    }

    @Test
    void testResourceEquality() {
        ClassPathResource resource1 = new ClassPathResource("test.properties");
        ClassPathResource resource2 = new ClassPathResource("test.properties");
        
        assertEquals(resource1, resource2);
        assertEquals(resource1.hashCode(), resource2.hashCode());
    }

    @Test
    void testResourceCreateRelative(@TempDir Path tempDir) throws IOException {
        Path baseFile = tempDir.resolve("base.txt");
        Files.write(baseFile, "base".getBytes());
        
        FileSystemResource baseResource = new FileSystemResource(baseFile.toFile());
        Resource relativeResource = baseResource.createRelative("relative.txt");
        
        assertNotNull(relativeResource);
        assertTrue(relativeResource instanceof FileSystemResource);
    }

    @Test
    void testResourceDescription() {
        ClassPathResource resource = new ClassPathResource("test.properties");
        String description = resource.getDescription();
        
        assertNotNull(description);
        assertTrue(description.contains("class path resource"));
        assertTrue(description.contains("test.properties"));
    }
}

