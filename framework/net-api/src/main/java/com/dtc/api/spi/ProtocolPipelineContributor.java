package com.dtc.api.spi;

import com.dtc.api.ProtocolExtension;
import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import io.netty.channel.ChannelPipeline;

public interface ProtocolPipelineContributor {
    @NotNull
    String protocolName();

    void configurePipeline(@NotNull ChannelPipeline pipeline, @Nullable ProtocolExtension extension);
}
