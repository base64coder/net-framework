package com.dtc.core.network.netty.codec;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 消息解码器基类
 * 提供通用的消息解码基础实现
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public abstract class MessageDecoder extends ByteToMessageDecoder {

    private static final Logger log = LoggerFactory.getLogger(MessageDecoder.class);

    @Override
    protected void decode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in, @NotNull List<Object> out)
            throws Exception {
        try {
            // 检查是否有足够的数据可以解码
            if (!isDecodable(in)) {
                return;
            }

            // 调用子类实现的解码逻辑
            Object message = doDecode(ctx, in);
            if (message != null) {
                out.add(message);
                log.debug("Message decoded successfully: {} bytes", in.readableBytes());
            }

        } catch (Exception e) {
            log.error("Failed to decode message", e);
            // 可以通过路由管理器实现错误处理逻辑
            handleDecodeError(ctx, e);
        }
    }

    /**
     * 检查是否可以解码
     * 
     * @param in 输入缓冲区
     * @return 是否可以解码
     */
    protected abstract boolean isDecodable(@NotNull ByteBuf in);

    /**
     * 调用子类实现的解码逻辑
     * 
     * @param ctx 通道上下文
     * @param in  输入缓冲区
     * @return 解码后的消息，null表示数据不完整，等待更多数据
     */
    @Nullable
    protected abstract Object doDecode(@NotNull ChannelHandlerContext ctx, @NotNull ByteBuf in);

    /**
     * 处理解码错误
     * 
     * @param ctx   通道上下文
     * @param error 错误信息
     */
    protected void handleDecodeError(@NotNull ChannelHandlerContext ctx, @NotNull Exception error) {
        log.warn("Decode error occurred, closing connection: {}", ctx.channel().remoteAddress());
        ctx.close();
    }
}
