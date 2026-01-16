package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UrlResource 详细测试
 */
class UrlResourceTest {

    @Test
    void testUrlResourceWithURL() throws IOException {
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
    void testUrlResourceWithURI() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        URI uri = tempFile.toURI();
        UrlResource resource = new UrlResource(uri);
        
        assertTrue(resource.exists());
        assertNotNull(resource.getURI());
    }

    @Test
    void testUrlResourceWithString() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        String path = tempFile.toURI().toString();
        UrlResource resource = new UrlResource(path);
        
        assertTrue(resource.exists());
    }

    @Test
    void testUrlResourceClasspathRejected() {
        assertThrows(IllegalArgumentException.class, () -> {
            new UrlResource("classpath:test.properties");
        });
    }

    @Test
    void testUrlResourceGetFile() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        File file = resource.getFile();
        
        assertEquals(tempFile, file);
    }

    @Test
    void testUrlResourceGetFileNonFileProtocol() throws IOException {
        // 测试非 file 协议的 URL
        URL url = new URL("http://example.com/test.txt");
        UrlResource resource = new UrlResource(url);
        
        assertThrows(IOException.class, () -> {
            resource.getFile();
        });
    }

    @Test
    void testUrlResourceContentLength() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        java.io.FileWriter writer = new java.io.FileWriter(tempFile);
        writer.write("test content");
        writer.close();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        long length = resource.contentLength();
        
        assertTrue(length > 0);
    }

    @Test
    void testUrlResourceLastModified() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        long modified = resource.lastModified();
        
        assertTrue(modified > 0);
    }

    @Test
    void testUrlResourceCreateRelative() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        Resource relative = resource.createRelative("relative.txt");
        
        assertNotNull(relative);
        assertTrue(relative instanceof UrlResource);
    }

    @Test
    void testUrlResourceGetFilename() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        UrlResource resource = new UrlResource(tempFile.toURI().toURL());
        String filename = resource.getFilename();
        
        assertNotNull(filename);
        assertTrue(filename.contains("test"));
    }

    @Test
    void testUrlResourceEquals() throws IOException {
        File tempFile = File.createTempFile("test", ".txt");
        tempFile.deleteOnExit();
        
        UrlResource resource1 = new UrlResource(tempFile.toURI().toURL());
        UrlResource resource2 = new UrlResource(tempFile.toURI().toURL());
        
        assertEquals(resource1, resource2);
        assertEquals(resource1.hashCode(), resource2.hashCode());
    }

    @Test
    void testUrlResourceExistsHttp() throws IOException {
        // 测试 HTTP URL（可能不存在，但不应抛异常）
        UrlResource resource = new UrlResource("http://example.com/nonexistent.txt");
        // exists() 可能返回 false，但不应该抛异常
        assertFalse(resource.exists());
    }
}

