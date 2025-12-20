package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileSystemResource 测试
 */
class FileSystemResourceTest {

    @Test
    void testFileSystemResourceWithFile(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
        assertTrue(resource.isFile());
        assertEquals("test content", resource.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).trim());
    }

    @Test
    void testFileSystemResourceWithPath(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile);
        
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
        assertTrue(resource.isFile());
    }

    @Test
    void testFileSystemResourceWithString(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toString());
        
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
    }

    @Test
    void testFileSystemResourceGetFile(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        File file = resource.getFile();
        
        assertEquals(testFile.toFile(), file);
    }

    @Test
    void testFileSystemResourceGetFilePath(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile);
        Path path = resource.getFilePath();
        
        assertEquals(testFile, path);
    }

    @Test
    void testFileSystemResourceGetURL(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        java.net.URL url = resource.getURL();
        
        assertNotNull(url);
        assertTrue(url.getProtocol().equals("file"));
    }

    @Test
    void testFileSystemResourceGetURI(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        java.net.URI uri = resource.getURI();
        
        assertNotNull(uri);
    }

    @Test
    void testFileSystemResourceContentLength(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        byte[] content = "test content".getBytes();
        Files.write(testFile, content);
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        long length = resource.contentLength();
        
        assertEquals(content.length, length);
    }

    @Test
    void testFileSystemResourceLastModified(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        long modified = resource.lastModified();
        
        assertTrue(modified > 0);
    }

    @Test
    void testFileSystemResourceCreateRelative(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        Resource relative = resource.createRelative("relative.txt");
        
        assertNotNull(relative);
        assertTrue(relative instanceof FileSystemResource);
    }

    @Test
    void testFileSystemResourceGetFilename(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource = new FileSystemResource(testFile.toFile());
        String filename = resource.getFilename();
        
        assertNotNull(filename);
        assertEquals("test.txt", filename);
    }

    @Test
    void testFileSystemResourceNotExists() {
        FileSystemResource resource = new FileSystemResource("/nonexistent/file.txt");
        
        assertFalse(resource.exists());
    }

    @Test
    void testFileSystemResourceEquals(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        FileSystemResource resource1 = new FileSystemResource(testFile.toFile());
        FileSystemResource resource2 = new FileSystemResource(testFile.toFile());
        
        assertEquals(resource1, resource2);
        assertEquals(resource1.hashCode(), resource2.hashCode());
    }
}

