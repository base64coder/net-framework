package com.dtc.api.spi;

import com.dtc.api.annotations.NotNull;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;

public interface GatewayBinaryDispatcher {
    /**
     * 尝试接管并分发游戏二进制帧（如 TCP 0x10/0x11 帧或 WebSocket BinaryWebSocketFrame）。
     * 注意引用计数契约：调用方保留 framePayload 的所有权并在调用结束后释放；
     * 若实现类需要跨线程异步处理，必须自行拷贝字节数组或调用 retain()。
     *
     * @return true 表示已由游戏网关接管处理；false 表示回退给存量协议处理器。
     */
    boolean tryDispatch(@NotNull ChannelHandlerContext ctx, @NotNull String transportProtocol, @NotNull ByteBuf framePayload);
}
