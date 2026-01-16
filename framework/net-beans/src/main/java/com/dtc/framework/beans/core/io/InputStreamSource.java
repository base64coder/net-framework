package com.dtc.framework.beans.core.io;

import java.io.IOException;
import java.io.InputStream;

/**
 * 输入流源接口
 * 提供获取输入流的能力
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public interface InputStreamSource {
    
    /**
     * 返回资源的输入流
     * 
     * @return 输入流
     * @throws IOException 如果无法打开输入流
     */
    InputStream getInputStream() throws IOException;
}

