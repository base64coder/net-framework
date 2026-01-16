package com.dtc.framework.beans.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AbstractResource 测试
 */
class AbstractResourceTest {

    @Test
    void testAbstractResourceExists(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        assertTrue(resource.exists());
    }

    @Test
    void testAbstractResourceIsReadable(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        assertTrue(resource.isReadable());
    }

    @Test
    void testAbstractResourceIsOpen() {
        AbstractResource resource = new TestResource(null);
        assertFalse(resource.isOpen());
    }

    @Test
    void testAbstractResourceIsFile(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        // AbstractResource 默认返回 false，除非子类重写
        assertFalse(resource.isFile());
    }

    @Test
    void testAbstractResourceGetURL() {
        AbstractResource resource = new TestResource(null);
        assertThrows(IOException.class, () -> {
            resource.getURL();
        });
    }

    @Test
    void testAbstractResourceGetURI(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        assertThrows(IOException.class, () -> {
            resource.getURI();
        });
    }

    @Test
    void testAbstractResourceGetFile() {
        AbstractResource resource = new TestResource(null);
        assertThrows(IOException.class, () -> {
            resource.getFile();
        });
    }

    @Test
    void testAbstractResourceGetFilePath(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        // 创建一个不重写 getFile() 的资源，这样会抛出异常
        AbstractResource resource = new AbstractResource() {
            @Override
            public InputStream getInputStream() throws IOException {
                return Files.newInputStream(testFile);
            }
            
            @Override
            public String getDescription() {
                return "test resource";
            }
        };
        // getFilePath() 会调用 getFile()，而 getFile() 会抛异常
        assertThrows(IOException.class, () -> {
            resource.getFilePath();
        });
    }

    @Test
    void testAbstractResourceReadableChannel(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        assertNotNull(resource.readableChannel());
    }

    @Test
    void testAbstractResourceContentLength(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test content".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        long length = resource.contentLength();
        assertTrue(length > 0);
    }

    @Test
    void testAbstractResourceLastModified(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.write(testFile, "test".getBytes());
        
        AbstractResource resource = new TestResource(testFile.toFile());
        long modified = resource.lastModified();
        assertTrue(modified >= 0);
    }

    @Test
    void testAbstractResourceCreateRelative() {
        AbstractResource resource = new TestResource(null);
        assertThrows(IOException.class, () -> {
            resource.createRelative("relative.txt");
        });
    }

    @Test
    void testAbstractResourceGetFilename() {
        AbstractResource resource = new TestResource(null);
        assertNull(resource.getFilename());
    }

    @Test
    void testAbstractResourceToString() {
        AbstractResource resource = new TestResource(null);
        String description = resource.toString();
        assertNotNull(description);
        assertEquals(resource.getDescription(), description);
    }

    @Test
    void testAbstractResourceEquals() {
        AbstractResource resource1 = new TestResource(null);
        AbstractResource resource2 = new TestResource(null);
        
        // 相同描述的 Resource 应该相等
        assertEquals(resource1, resource2);
        assertEquals(resource1.hashCode(), resource2.hashCode());
    }

    // 测试用的 Resource 实现
    static class TestResource extends AbstractResource {
        private final File file;
        
        TestResource(File file) {
            this.file = file;
        }
        
        @Override
        public InputStream getInputStream() throws IOException {
            if (file != null && file.exists()) {
                return Files.newInputStream(file.toPath());
            }
            throw new IOException("File not found");
        }
        
        @Override
        public String getDescription() {
            return "Test Resource";
        }
        
        @Override
        public boolean exists() {
            return file != null && file.exists();
        }
        
        @Override
        public File getFile() throws IOException {
            if (file != null) {
                return file;
            }
            throw new IOException("File not available");
        }
    }
}

