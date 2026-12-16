package com.dtc.gateway.router;

import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.session.GameSession;
import io.netty.channel.ChannelHandlerContext;

/**
 * 网关本地指令处理器函数式接口（零动态代理反射开销）。
 */
@FunctionalInterface
public interface GameCmdHandler {

    /**
     * 处理上行 {@link GamePacket}，返回非 {@code null} 时由网关自动回写响应帧。
     */
    GamePacket handle(ChannelHandlerContext ctx, GameSession session, GamePacket request) throws Exception;
}
