package com.dtc.tcp;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.api.spi.ProtocolPipelineContributor;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.LengthFieldPrepender;

/**
 * TCP 协议 Pipeline 装配器（4 字节长度域拆包/组包）。
 */
public class TcpPipelineContributor implements ProtocolPipelineContributor {

    private static final int MAX_FRAME_LENGTH = 1024 * 1024;

    @Override
    @NotNull
    public String protocolName() {
        return "tcp";
    }

    @Override
    public void configurePipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension) {
        pipeline.addLast("frameDecoder", new LengthFieldBasedFrameDecoder(MAX_FRAME_LENGTH, 0, 4, 0, 4));
        pipeline.addLast("frameEncoder", new LengthFieldPrepender(4));
    }
}
