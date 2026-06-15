package com.dtc.core.network.mqtt.auth;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;

import jakarta.inject.Singleton;

/**
 * 用户名/密码认证；无凭证时是否允许由 {@code allowAnonymous} 控制。
 */
@Singleton
public class UsernamePasswordMqttAuthenticator extends AbstractMqttAuthenticator {

    private final Map<String, String> users = new ConcurrentHashMap<>();
    private volatile boolean allowAnonymous = true;

    public UsernamePasswordMqttAuthenticator() {
    }

    public UsernamePasswordMqttAuthenticator(@NotNull Map<String, String> users, boolean allowAnonymous) {
        this.users.putAll(users);
        this.allowAnonymous = allowAnonymous;
    }

    public void setAllowAnonymous(boolean allowAnonymous) {
        this.allowAnonymous = allowAnonymous;
    }

    public void putUser(@NotNull String username, @NotNull String password) {
        users.put(username, password);
    }

    public void clearUsers() {
        users.clear();
    }

    @NotNull
    public Map<String, String> getUsersView() {
        return Collections.unmodifiableMap(users);
    }

    @Override
    @NotNull
    protected MqttAuthResult doAuthenticate(@NotNull Mqtt3Connect connect) {
        String username = connect.getUsername();
        byte[] password = connect.getPassword();
        if (username == null && password == null) {
            return allowAnonymous ? MqttAuthResult.ok() : MqttAuthResult.badCredentials();
        }
        if (username == null || password == null) {
            return MqttAuthResult.badCredentials();
        }
        String expected = users.get(username);
        if (expected == null) {
            return MqttAuthResult.badCredentials();
        }
        String provided = new String(password, StandardCharsets.UTF_8);
        return expected.equals(provided) ? MqttAuthResult.ok() : MqttAuthResult.badCredentials();
    }
}
