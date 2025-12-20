package com.dtc.framework.beans.core.io;

import com.dtc.api.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.channels.ReadableByteChannel;
import java.nio.charset.Charset;
import java.nio.file.Path;

/**
 * 资源描述符接口
 * 抽象底层资源的实际类型，如文件或类路径资源
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface Resource extends InputStreamSource {
    
    /**
     * 判断资源是否实际存在于物理形式
     * 
     * @return 如果资源存在返回 true
     */
    boolean exists();
    
    /**
     * 指示是否可以通过 {@link #getInputStream()} 读取此资源的非空内容
     * 
     * @return 如果可读返回 true
     */
    default boolean isReadable() {
        return exists();
    }
    
    /**
     * 指示此资源是否表示具有开放流的句柄
     * 
     * @return 如果是开放流返回 true
     */
    default boolean isOpen() {
        return false;
    }
    
    /**
     * 判断此资源是否表示文件系统中的文件
     * 
     * @return 如果是文件返回 true
     */
    default boolean isFile() {
        return false;
    }
    
    /**
     * 返回此资源的 URL 句柄
     * 
     * @return URL
     * @throws IOException 如果资源无法解析为 URL
     */
    URL getURL() throws IOException;
    
    /**
     * 返回此资源的 URI 句柄
     * 
     * @return URI
     * @throws IOException 如果资源无法解析为 URI
     */
    URI getURI() throws IOException;
    
    /**
     * 返回此资源的 File 句柄
     * 
     * @return File
     * @throws IOException 如果资源无法解析为文件
     */
    File getFile() throws IOException;
    
    /**
     * 返回此资源的 NIO Path 句柄
     * 
     * @return Path
     * @throws IOException 如果资源无法解析为文件
     */
    default Path getFilePath() throws IOException {
        return getFile().toPath();
    }
    
    /**
     * 返回可读字节通道
     * 
     * @return 字节通道
     * @throws IOException 如果无法打开通道
     */
    default ReadableByteChannel readableChannel() throws IOException {
        return java.nio.channels.Channels.newChannel(getInputStream());
    }
    
    /**
     * 返回此资源的内容作为字节数组
     * 
     * @return 字节数组
     * @throws IOException 如果无法读取内容
     */
    default byte[] getContentAsByteArray() throws IOException {
        try (InputStream is = getInputStream()) {
            return is.readAllBytes();
        }
    }
    
    /**
     * 返回此资源的内容作为字符串，使用指定的字符集
     * 
     * @param charset 字符集
     * @return 字符串内容
     * @throws IOException 如果无法读取内容
     */
    default String getContentAsString(Charset charset) throws IOException {
        try (InputStream is = getInputStream();
             java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(is, charset))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            return sb.toString();
        }
    }
    
    /**
     * 确定此资源的内容长度
     * 
     * @return 内容长度
     * @throws IOException 如果资源无法解析
     */
    long contentLength() throws IOException;
    
    /**
     * 确定此资源的最后修改时间戳
     * 
     * @return 最后修改时间戳
     * @throws IOException 如果资源无法解析
     */
    long lastModified() throws IOException;
    
    /**
     * 创建相对于此资源的资源
     * 
     * @param relativePath 相对路径
     * @return 相对资源的句柄
     * @throws IOException 如果相对资源无法确定
     */
    Resource createRelative(String relativePath) throws IOException;
    
    /**
     * 确定此资源的文件名
     * 
     * @return 文件名，如果没有文件名返回 null
     */
    @Nullable String getFilename();
    
    /**
     * 返回此资源的描述
     * 用于处理资源时的错误输出
     * 
     * @return 资源描述
     */
    String getDescription();
}

