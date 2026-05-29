package com.dtc.core.messaging.fixture.game;

import com.dtc.annotations.web.MessageHandler;
import com.dtc.annotations.web.TcpHandler;
import com.dtc.core.network.BusinessCode;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.exception.ApiException;

import io.netty.channel.ChannelHandlerContext;

/**
 * 游戏网关风格命令处理器（测试 fixture，无外部依赖）。
 */
@MessageHandler(protocol = "TCP")
public class GatewayGameTcpHandler {

    @TcpHandler("game:heartbeat")
    public String heartbeat(ChannelHandlerContext ctx, String data) {
        return "ok";
    }

    @TcpHandler("match:quick")
    public String matchQuick(ChannelHandlerContext ctx, String data) {
        return "{\"queued\":true,\"mode\":\"quick\"}";
    }

    @TcpHandler("^join:.*")
    public ResponseEntity<String> joinRoom(ChannelHandlerContext ctx, String data) {
        String roomId = data.substring("join:".length());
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
