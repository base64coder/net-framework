package com.dtc.core.network.tcp;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.exception.NetworkMessageExceptionSupport;

import io.netty.channel.ChannelHandlerContext;

/**
 * TCP 消息发送辅助类（与 {@link TcpFraming} 及 Netty 长度域编解码一致）。
 */
@Singleton
public class TcpMessageHelper {

    private static final Logger log = LoggerFactory.getLogger(TcpMessageHelper.class);

    private final NetworkMessageExceptionSupport exceptionSupport;

    @Inject
    public TcpMessageHelper(@NotNull NetworkMessageExceptionSupport exceptionSupport) {
        this.exceptionSupport = exceptionSupport;
        log.info("Creating TCP Message Helper instance");
    }

    public void sendDataResponse(@NotNull ChannelHandlerContext ctx, @NotNull String response) {
        try {
            TcpFraming.writeData(ctx, response);
            log.debug("Sent TCP data response: {}", response);
        } catch (Exception e) {
            log.error("Failed to send TCP response", e);
        }
    }

    public void sendErrorResponse(@NotNull ChannelHandlerContext ctx, @NotNull Throwable error) {
        try {
            byte[] payload = exceptionSupport.toErrorPayload("TCP", error);
            TcpFraming.writeError(ctx, payload);
        } catch (Exception e) {
            log.error("Failed to send TCP error response", e);
        }
    }

    public void sendHeartbeatResponse(@NotNull ChannelHandlerContext ctx) {
        TcpFraming.writeHeartbeatAck(ctx);
    }
}
