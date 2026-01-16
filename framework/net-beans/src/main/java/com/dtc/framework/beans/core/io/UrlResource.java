package com.dtc.framework.beans.core.io;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;

/**
 * URL 资源实现
 * 从 URL 加载资源
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class UrlResource extends AbstractResource {
    
    private final URL url;
    private final URI uri;
    private volatile URL cleanedUrl;
    
    public UrlResource(URL url) {
        if (url == null) {
            throw new IllegalArgumentException("URL must not be null");
        }
        this.url = url;
        this.uri = null;
    }
    
    public UrlResource(URI uri) throws IOException {
        if (uri == null) {
            throw new IllegalArgumentException("URI must not be null");
        }
        this.uri = uri;
        this.url = null;
    }
    
    public UrlResource(String path) throws IOException {
        if (path == null) {
            throw new IllegalArgumentException("Path must not be null");
        }
        if (path.startsWith("classpath:")) {
            throw new IllegalArgumentException("classpath: URLs cannot be represented as URL resource");
        }
        try {
            this.uri = new URI(path);
            this.url = null;
        } catch (java.net.URISyntaxException e) {
            throw new IOException("Invalid URI: " + path, e);
        }
    }
    
    @Override
    public boolean exists() {
        try {
            URL url = getURLInternal();
            if (url.getProtocol().equals("file")) {
                return new File(url.getFile()).exists();
            } else {
                URLConnection con = url.openConnection();
                customizeConnection(con);
                HttpURLConnection httpCon = (con instanceof HttpURLConnection ? (HttpURLConnection) con : null);
                if (httpCon != null) {
                    int code = httpCon.getResponseCode();
                    if (code == HttpURLConnection.HTTP_OK) {
                        return true;
                    } else if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        return false;
                    }
                }
                if (con.getContentLengthLong() >= 0) {
                    return true;
                }
                if (httpCon != null) {
                    httpCon.disconnect();
                    return false;
                } else {
                    try (InputStream is = con.getInputStream()) {
                        return true;
                    }
                }
            }
        } catch (IOException ex) {
            return false;
        }
    }
    
    @Override
    public boolean isReadable() {
        try {
            URL url = getURLInternal();
            if (url.getProtocol().equals("file")) {
                File file = new File(url.getFile());
                return (file.canRead() && !file.isDirectory());
            } else {
                return true;
            }
        } catch (IOException ex) {
            return false;
        }
    }
    
    @Override
    public InputStream getInputStream() throws IOException {
        URL url = getURLInternal();
        URLConnection con = url.openConnection();
        customizeConnection(con);
        try {
            return con.getInputStream();
        } catch (FileNotFoundException ex) {
            if (con instanceof HttpURLConnection) {
                ((HttpURLConnection) con).disconnect();
            }
            throw ex;
        }
    }
    
    protected void customizeConnection(URLConnection con) throws IOException {
        con.setUseCaches(con.getClass().getSimpleName().startsWith("JNLP"));
    }
    
    @Override
    public URL getURL() throws IOException {
        return getURLInternal();
    }
    
    private URL getURLInternal() throws IOException {
        if (this.url != null) {
            return this.url;
        }
        if (this.uri != null) {
            return this.uri.toURL();
        }
        throw new IOException("URL and URI are both null");
    }
    
    @Override
    public URI getURI() throws IOException {
        if (this.uri != null) {
            return this.uri;
        }
        try {
            return getURLInternal().toURI();
        } catch (java.net.URISyntaxException e) {
            throw new IOException("Cannot convert URL to URI", e);
        }
    }
    
    @Override
    public File getFile() throws IOException {
        URL url = getURLInternal();
        if (url.getProtocol().equals("file")) {
            return new File(url.getFile());
        } else {
            throw new FileNotFoundException(getDescription() + " cannot be resolved to absolute file path " +
                    "because it does not reside in the file system: " + url);
        }
    }
    
    @Override
    public long contentLength() throws IOException {
        URL url = getURLInternal();
        URLConnection con = url.openConnection();
        customizeConnection(con);
        return con.getContentLengthLong();
    }
    
    @Override
    public long lastModified() throws IOException {
        URL url = getURLInternal();
        URLConnection con = url.openConnection();
        customizeConnection(con);
        return con.getLastModified();
    }
    
    @Override
    public Resource createRelative(String relativePath) throws IOException {
        if (relativePath.startsWith("/")) {
            relativePath = relativePath.substring(1);
        }
        return new UrlResource(new URL(getURLInternal(), relativePath));
    }
    
    @Override
    public String getFilename() {
        String filename = null;
        try {
            String path = getURLInternal().getPath();
            int separatorIndex = path.lastIndexOf('/');
            if (separatorIndex != -1) {
                filename = path.substring(separatorIndex + 1);
            }
        } catch (Exception ex) {
            // 忽略
        }
        return filename;
    }
    
    @Override
    public String getDescription() {
        return "URL [" + (this.url != null ? this.url : this.uri) + "]";
    }
    
    @Override
    public boolean equals(Object other) {
        return (this == other || (other instanceof UrlResource &&
                getDescription().equals(((UrlResource) other).getDescription())));
    }
    
    @Override
    public int hashCode() {
        return getDescription().hashCode();
    }
}

