package com.dtc.core.bootstrap.launcher;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.network.netty.NettyServer;

/**
 * 在 Netty 启动完成后将绑定摘要打印到控制台，文案与 {@link NettyServer#formatPortBindingSummaryLine()} /
 * Netty 启动日志一致。
 */
public final class NetworkBindSummaryPrinter {

    private NetworkBindSummaryPrinter() {
    }

    public static void printToConsole(@NotNull NettyServer nettyServer) {
        System.out.println(nettyServer.formatPortBindingSummaryLine());
    }
}
