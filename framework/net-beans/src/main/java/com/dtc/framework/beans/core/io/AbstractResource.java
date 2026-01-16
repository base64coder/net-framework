package com.dtc.framework.beans.core.io;


import com.dtc.api.annotations.Nullable;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.channels.ReadableByteChannel;
import java.nio.file.Path;

/**
 * Resource 实现的便利基类
 * 预实现典型行为
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public abstract class AbstractResource implements Resource {
    
    /**
     * 检查文件是否存在，如果无法检查文件则回退到检查输入流
     */
    @Override
    public boolean exists() {
        if (isFile()) {
            try {
                return getFile().exists();
            } catch (IOException ex) {
                // 忽略
            }
        }
        // 回退到流存在性检查
        try (InputStream is = getInputStream()) {
            return true;
        } catch (Throwable ex) {
            return false;
        }
    }
    
    @Override
    public boolean isReadable() {
        return exists();
    }
    
    @Override
    public boolean isOpen() {
        return false;
    }
    
    @Override
    public boolean isFile() {
        return false;
    }
    
    @Override
    public URL getURL() throws IOException {
        throw new FileNotFoundException(getDescription() + " cannot be resolved to URL");
    }
    
    @Override
    public URI getURI() throws IOException {
        URL url = getURL();
        try {
            return url.toURI();
        } catch (URISyntaxException ex) {
            throw new IOException("Invalid URI [" + url + "]", ex);
        }
    }
    
    @Override
    public File getFile() throws IOException {
        throw new FileNotFoundException(getDescription() + " cannot be resolved to absolute file path");
    }
    
    @Override
    public Path getFilePath() throws IOException {
        return getFile().toPath();
    }
    
    @Override
    public ReadableByteChannel readableChannel() throws IOException {
        return java.nio.channels.Channels.newChannel(getInputStream());
    }
    
    @Override
    public long contentLength() throws IOException {
        try (InputStream is = getInputStream()) {
            long size = 0;
            byte[] buf = new byte[256];
            int read;
            while ((read = is.read(buf)) != -1) {
                size += read;
            }
            return size;
        }
    }
    
    @Override
    public long lastModified() throws IOException {
        File file = getFile();
        if (file.exists()) {
            return file.lastModified();
        }
        return 0;
    }
    
    @Override
    public Resource createRelative(String relativePath) throws IOException {
        throw new FileNotFoundException("Cannot create a relative resource for " + getDescription());
    }
    
    @Override
    @Nullable
    public String getFilename() {
        return null;
    }
    
    @Override
    public String toString() {
        return getDescription();
    }
    
    @Override
    public boolean equals(@Nullable Object other) {
        return (this == other || (other instanceof Resource &&
                ((Resource) other).getDescription().equals(getDescription())));
    }
    
    @Override
    public int hashCode() {
        return getDescription().hashCode();
    }
}

