package com.dtc.framework.beans.core.io;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 文件系统资源实现
 * 从文件系统加载资源
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class FileSystemResource extends AbstractResource {
    
    private final File file;
    private final Path filePath;
    private final String path;
    
    public FileSystemResource(File file) {
        if (file == null) {
            throw new IllegalArgumentException("File must not be null");
        }
        this.file = file;
        this.filePath = file.toPath();
        this.path = file.getAbsolutePath();
    }
    
    public FileSystemResource(String path) {
        this.file = new File(path);
        this.filePath = this.file.toPath();
        this.path = path;
    }
    
    public FileSystemResource(Path filePath) {
        if (filePath == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        this.filePath = filePath.normalize().toAbsolutePath();
        this.file = this.filePath.toFile();
        this.path = this.filePath.toString();
    }
    
    @Override
    public boolean exists() {
        return this.file.exists();
    }
    
    @Override
    public boolean isReadable() {
        return (this.file.canRead() && !this.file.isDirectory());
    }
    
    @Override
    public boolean isFile() {
        return true;
    }
    
    @Override
    public File getFile() {
        return this.file;
    }
    
    @Override
    public Path getFilePath() {
        return this.filePath;
    }
    
    @Override
    public InputStream getInputStream() throws IOException {
        try {
            return Files.newInputStream(this.filePath);
        } catch (java.nio.file.NoSuchFileException ex) {
            throw new FileNotFoundException(ex.getMessage());
        }
    }
    
    @Override
    public URL getURL() throws IOException {
        return this.filePath.toUri().toURL();
    }
    
    @Override
    public URI getURI() throws IOException {
        return this.filePath.toUri();
    }
    
    @Override
    public long contentLength() throws IOException {
        return this.file.length();
    }
    
    @Override
    public long lastModified() throws IOException {
        return this.file.lastModified();
    }
    
    @Override
    public Resource createRelative(String relativePath) throws IOException {
        String pathToUse = relativePath.replace('/', File.separatorChar);
        return new FileSystemResource(this.file.toPath().resolve(pathToUse).toFile());
    }
    
    @Override
    public String getFilename() {
        return this.file.getName();
    }
    
    @Override
    public String getDescription() {
        return "file [" + this.file.getAbsolutePath() + "]";
    }
    
    @Override
    public boolean equals(Object other) {
        return (this == other || (other instanceof FileSystemResource &&
                this.path.equals(((FileSystemResource) other).path)));
    }
    
    @Override
    public int hashCode() {
        return this.path.hashCode();
    }
}

