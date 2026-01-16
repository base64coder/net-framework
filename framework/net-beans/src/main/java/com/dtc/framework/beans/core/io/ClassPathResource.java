package com.dtc.framework.beans.core.io;

import com.dtc.api.annotations.Nullable;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;

/**
 * 类路径资源实现
 * 从类路径加载资源
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class ClassPathResource extends AbstractResource {
    
    private final String path;
    @Nullable
    private final ClassLoader classLoader;
    @Nullable
    private final Class<?> clazz;
    
    public ClassPathResource(String path) {
        this(path, (ClassLoader) null);
    }
    
    public ClassPathResource(String path, @Nullable ClassLoader classLoader) {
        if (path == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        String pathToUse = path;
        if (pathToUse.startsWith("/")) {
            pathToUse = pathToUse.substring(1);
        }
        this.path = pathToUse;
        this.classLoader = (classLoader != null ? classLoader : getDefaultClassLoader());
        this.clazz = null;
    }
    
    public ClassPathResource(String path, @Nullable Class<?> clazz) {
        if (path == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        String pathToUse = path;
        if (pathToUse.startsWith("/")) {
            pathToUse = pathToUse.substring(1);
        }
        this.path = pathToUse;
        this.classLoader = null;
        this.clazz = clazz;
    }
    
    @Override
    public boolean exists() {
        return (resolveURL() != null);
    }
    
    @Override
    public URL getURL() throws IOException {
        URL url = resolveURL();
        if (url == null) {
            throw new FileNotFoundException(getDescription() + " cannot be resolved to URL because it does not exist");
        }
        return url;
    }
    
    @Nullable
    protected URL resolveURL() {
        if (this.clazz != null) {
            return this.clazz.getResource(this.path);
        } else if (this.classLoader != null) {
            return this.classLoader.getResource(this.path);
        } else {
            return ClassLoader.getSystemResource(this.path);
        }
    }
    
    @Override
    public InputStream getInputStream() throws IOException {
        InputStream is;
        if (this.clazz != null) {
            is = this.clazz.getResourceAsStream(this.path);
        } else if (this.classLoader != null) {
            is = this.classLoader.getResourceAsStream(this.path);
        } else {
            is = ClassLoader.getSystemResourceAsStream(this.path);
        }
        if (is == null) {
            throw new FileNotFoundException(getDescription() + " cannot be opened because it does not exist");
        }
        return is;
    }
    
    @Override
    public String getFilename() {
        int lastSeparatorIndex = this.path.lastIndexOf('/');
        return (lastSeparatorIndex != -1 ? this.path.substring(lastSeparatorIndex + 1) : this.path);
    }
    
    @Override
    public Resource createRelative(String relativePath) throws IOException {
        String pathToUse = relativePath;
        if (pathToUse.startsWith("/")) {
            pathToUse = pathToUse.substring(1);
        }
        String newPath = this.path;
        if (newPath.endsWith("/")) {
            newPath = newPath + pathToUse;
        } else {
            int lastSlash = newPath.lastIndexOf('/');
            if (lastSlash != -1) {
                newPath = newPath.substring(0, lastSlash + 1) + pathToUse;
            } else {
                newPath = pathToUse;
            }
        }
        if (this.clazz != null) {
            return new ClassPathResource(newPath, this.clazz);
        } else {
            return new ClassPathResource(newPath, this.classLoader);
        }
    }
    
    @Override
    public String getDescription() {
        StringBuilder builder = new StringBuilder("class path resource [");
        String pathToUse = this.path;
        if (this.clazz != null && !pathToUse.startsWith("/")) {
            String qualifiedPath = this.clazz.getName().substring(0, this.clazz.getName().lastIndexOf('.')).replace('.', '/') + "/" + pathToUse;
            builder.append(qualifiedPath);
        } else {
            builder.append(pathToUse);
        }
        builder.append(']');
        return builder.toString();
    }
    
    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ClassPathResource)) {
            return false;
        }
        ClassPathResource otherRes = (ClassPathResource) other;
        return (this.path.equals(otherRes.path) &&
                this.clazz == otherRes.clazz &&
                this.classLoader == otherRes.classLoader);
    }
    
    @Override
    public int hashCode() {
        return this.path.hashCode();
    }
    
    @Nullable
    private static ClassLoader getDefaultClassLoader() {
        ClassLoader cl = null;
        try {
            cl = Thread.currentThread().getContextClassLoader();
        } catch (Throwable ex) {
            // 无法访问线程上下文类加载器
        }
        if (cl == null) {
            cl = ClassPathResource.class.getClassLoader();
            if (cl == null) {
                try {
                    cl = ClassLoader.getSystemClassLoader();
                } catch (Throwable ex) {
                    // 无法访问系统类加载器
                }
            }
        }
        return cl;
    }
    
    // 工具类
    private static class ResourceUtils {
        static String qualifiedResourcePath(Class<?> clazz, String resourceName) {
            return clazz.getName().substring(0, clazz.getName().lastIndexOf('.')).replace('.', '/') + "/" + resourceName;
        }
    }
}

