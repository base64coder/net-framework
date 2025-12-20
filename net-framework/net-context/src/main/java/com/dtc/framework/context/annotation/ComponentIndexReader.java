package com.dtc.framework.context.annotation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 组件索引文件读取器
 * 读取 META-INF/dtc-components.index 索引文件，提升启动速度
 * 
 * 索引文件格式（类似 Spring 的 spring.components）：
 * com.example.Service=com.dtc.framework.beans.annotation.Component
 * com.example.Repository=com.dtc.framework.beans.annotation.Component,com.dtc.framework.beans.annotation.Configuration
 * 
 * 每行格式：className=annotation1,annotation2,...
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public class ComponentIndexReader {
    
    private static final Logger log = LoggerFactory.getLogger(ComponentIndexReader.class);
    
    /**
     * 索引文件路径
     */
    private static final String INDEX_FILE = "META-INF/dtc-components.index";
    
    /**
     * 读取索引文件，获取指定包下的组件类名
     * 
     * @param basePackage 基础包名
     * @return 组件类名集合
     */
    public Set<String> readComponentNames(String basePackage) {
        Set<String> componentNames = new LinkedHashSet<>();
        
        try {
            ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
            if (classLoader == null) {
                classLoader = ClassLoader.getSystemClassLoader();
            }
            
            Enumeration<URL> resources = classLoader.getResources(INDEX_FILE);
            while (resources.hasMoreElements()) {
                URL url = resources.nextElement();
                readIndexFile(url, basePackage, componentNames);
            }
        } catch (IOException e) {
            log.debug("Failed to read component index file: {}", INDEX_FILE, e);
        }
        
        return componentNames;
    }
    
    /**
     * 读取单个索引文件
     */
    private void readIndexFile(URL url, String basePackage, Set<String> componentNames) {
        try (InputStream is = url.openStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue; // 跳过空行和注释
                }
                
                // 解析格式：className=annotation1,annotation2,...
                int equalsIndex = line.indexOf('=');
                if (equalsIndex == -1) {
                    continue; // 格式错误，跳过
                }
                
                String className = line.substring(0, equalsIndex).trim();
                
                // 检查是否在指定的包下
                if (className.startsWith(basePackage)) {
                    componentNames.add(className);
                }
            }
        } catch (IOException e) {
            log.warn("Failed to read index file: {}", url, e);
        }
    }
    
    /**
     * 检查索引文件是否存在
     * 
     * @return 是否存在索引文件
     */
    public boolean hasIndexFile() {
        try {
            ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
            if (classLoader == null) {
                classLoader = ClassLoader.getSystemClassLoader();
            }
            
            Enumeration<URL> resources = classLoader.getResources(INDEX_FILE);
            return resources.hasMoreElements();
        } catch (IOException e) {
            return false;
        }
    }
}
