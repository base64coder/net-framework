package com.dtc.core.network.mqtt.session;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.inject.Singleton;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MQTT 会话管理器
 * 
 * 管理所有客户端的会话
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
@Singleton
public class MqttSessionManager {
    
    private static final Logger log = LoggerFactory.getLogger(MqttSessionManager.class);
    
    // 客户端ID -> 会话
    private final Map<String, MqttSession> sessions = new ConcurrentHashMap<>();
    
    // 会话过期时间（秒），0 表示永不过期
    private long sessionExpiryInterval = 0;
    
    /**
     * 创建或恢复会话
     * 
     * @param clientId 客户端ID
     * @param cleanSession 是否清理会话
     * @param keepAlive Keep Alive 时间（秒）
     * @return 会话对象
     */
    @NotNull
    public MqttSession createOrRestoreSession(@NotNull String clientId, 
                                               boolean cleanSession, 
                                               long keepAlive) {
        if (cleanSession) {
            // Clean Session = true，删除旧会话，创建新会话
            MqttSession oldSession = sessions.remove(clientId);
            if (oldSession != null) {
                log.debug("Removed old session for client: {} (clean session)", clientId);
            }
            
            MqttSession newSession = new MqttSession(clientId, true, keepAlive);
            sessions.put(clientId, newSession);
            log.debug("Created new session for client: {}", clientId);
            return newSession;
        } else {
            // Clean Session = false，恢复或创建持久会话
            MqttSession session = sessions.get(clientId);
            if (session != null) {
                // 恢复现有会话
                session.updateActivityTime();
                log.debug("Restored session for client: {}", clientId);
                return session;
            } else {
                // 创建新持久会话
                MqttSession newSession = new MqttSession(clientId, false, keepAlive);
                sessions.put(clientId, newSession);
                log.debug("Created persistent session for client: {}", clientId);
                return newSession;
            }
        }
    }
    
    /**
     * 获取会话
     */
    @Nullable
    public MqttSession getSession(@NotNull String clientId) {
        return sessions.get(clientId);
    }
    
    /**
     * 移除会话
     */
    public void removeSession(@NotNull String clientId) {
        MqttSession session = sessions.remove(clientId);
        if (session != null) {
            log.debug("Removed session for client: {}", clientId);
        }
    }
    
    /**
     * 获取会话数量
     */
    public int getSessionCount() {
        return sessions.size();
    }
    
    /**
     * 清除所有会话
     */
    public void clear() {
        sessions.clear();
        log.info("All sessions cleared");
    }
}
