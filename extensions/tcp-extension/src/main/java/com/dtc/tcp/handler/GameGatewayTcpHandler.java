package com.dtc.tcp.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;
import com.dtc.core.network.tcp.TcpMessageHelper;

import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 棋牌/游戏网关示例命令（与 {@link ExampleTcpHandler} 一并由 tcp-extension 提供）。
 */
@MessageHandler(protocol = "TCP")
@Singleton
public class GameGatewayTcpHandler {

    private static final Logger log = LoggerFactory.getLogger(GameGatewayTcpHandler.class);

    private final TcpMessageHelper tcpMessageHelper;

    @Inject
    public GameGatewayTcpHandler(TcpMessageHelper tcpMessageHelper) {
        this.tcpMessageHelper = tcpMessageHelper;
    }

    @TcpHandler("game:heartbeat")
    public void gameHeartbeat(ChannelHandlerContext ctx, String data) {
        tcpMessageHelper.sendDataResponse(ctx, "ok");
    }

    @TcpHandler("match:quick")
    public void matchQuick(ChannelHandlerContext ctx, String data) {
        tcpMessageHelper.sendDataResponse(ctx, "{\"queued\":true,\"mode\":\"quick\"}");
    }

    @TcpHandler("^join:.*")
    public ResponseEntity<String> joinRoom(ChannelHandlerContext ctx, String data) {
        String roomId = data.substring("join:".length());
        log.info("Player joining room {}", roomId);
        return ResponseEntity.ok("{\"room\":\"" + roomId + "\",\"seat\":1}");
    }

    @TcpHandler("^auth:.*")
    public ResponseEntity<String> auth(ChannelHandlerContext ctx, String data) {
        String token = data.substring("auth:".length());
        if (token.isBlank()) {
            throw new ApiException(BusinessCode.UNAUTHORIZED, "INVALID_TOKEN");
        }
        return ResponseEntity.ok("{\"userId\":\"u-100\",\"token\":\"" + token + "\"}");
    }

    @TcpHandler("api:balance")
    public ResponseEntity<String> balance(ChannelHandlerContext ctx, String data) {
        return ResponseEntity.ok("{\"gold\":1000,\"diamond\":50}");
    }
}
