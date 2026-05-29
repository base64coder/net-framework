package com.dtc.core.network.netty;

import java.io.IOException;
import java.net.SocketException;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

/**
 * Netty 通道常见异常判定（客户端正常断开 vs 真实故障）。
 */
public final class ChannelExceptions {

    private ChannelExceptions() {
    }

    public static boolean isBenignClientDisconnect(@Nullable Throwable cause) {
        if (cause == null) {
            return false;
        }
        if (cause instanceof SocketException socketException) {
            String message = socketException.getMessage();
            if (message == null) {
                return false;
            }
            return message.contains("Connection reset")
                    || message.contains("Broken pipe")
                    || message.contains("Connection timed out");
        }
        if (cause instanceof IOException io && "Connection reset by peer".equals(io.getMessage())) {
            return true;
        }
        return false;
    }

    @NotNull
    public static Throwable rootCause(@NotNull Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null && current.getCause() != current) {
            if (current instanceof java.lang.reflect.InvocationTargetException
                    || current instanceof ExceptionInInitializerError) {
                current = current.getCause();
                continue;
            }
            break;
        }
        return current;
    }
}
