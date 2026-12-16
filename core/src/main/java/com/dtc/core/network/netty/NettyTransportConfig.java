package com.dtc.core.network.netty;

import java.io.File;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.Nullable;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.SelfSignedCertificate;
import jakarta.inject.Singleton;

/**
 * Netty 传输层运行参数配置：控制空闲检测（IdleStateHandler）、可选 TLS/WSS（SslContext）、
 * 写缓冲高低水位及调试期 WireHex 日志开关。
 */
@Singleton
public class NettyTransportConfig {

    private static final Logger log = LoggerFactory.getLogger(NettyTransportConfig.class);

    public static final String WIRE_LOG_PROPERTY = "dtc.netty.wireLogEnabled";
    public static final int DEFAULT_READER_IDLE_SECONDS = 90;
    public static final int DEFAULT_LOW_WATER_MARK = 32 * 1024;
    public static final int DEFAULT_HIGH_WATER_MARK = 64 * 1024;
    public static final int DEFAULT_SO_BACKLOG = 1024;

    private volatile int readerIdleSeconds = Integer.getInteger("dtc.netty.readerIdleSeconds",
            DEFAULT_READER_IDLE_SECONDS);
    private volatile int writerIdleSeconds = Integer.getInteger("dtc.netty.writerIdleSeconds", 0);
    private volatile int allIdleSeconds = Integer.getInteger("dtc.netty.allIdleSeconds", 0);

    private volatile int writeBufferLowWaterMark = DEFAULT_LOW_WATER_MARK;
    private volatile int writeBufferHighWaterMark = DEFAULT_HIGH_WATER_MARK;
    private volatile int soBacklog = DEFAULT_SO_BACKLOG;

    private volatile boolean wireLogEnabled = Boolean.getBoolean(WIRE_LOG_PROPERTY);

    private volatile boolean sslEnabled = Boolean.getBoolean("dtc.netty.sslEnabled");
    private volatile boolean selfSignedSsl = Boolean.getBoolean("dtc.netty.selfSignedSsl");
    private volatile @Nullable String certChainPath = System.getProperty("dtc.netty.sslCertPath");
    private volatile @Nullable String privateKeyPath = System.getProperty("dtc.netty.sslKeyPath");

    public int getReaderIdleSeconds() {
        return readerIdleSeconds;
    }

    public void setReaderIdleSeconds(int readerIdleSeconds) {
        this.readerIdleSeconds = readerIdleSeconds;
    }

    public int getWriterIdleSeconds() {
        return writerIdleSeconds;
    }

    public void setWriterIdleSeconds(int writerIdleSeconds) {
        this.writerIdleSeconds = writerIdleSeconds;
    }

    public int getAllIdleSeconds() {
        return allIdleSeconds;
    }

    public void setAllIdleSeconds(int allIdleSeconds) {
        this.allIdleSeconds = allIdleSeconds;
    }

    public int getWriteBufferLowWaterMark() {
        return writeBufferLowWaterMark;
    }

    public void setWriteBufferLowWaterMark(int writeBufferLowWaterMark) {
        this.writeBufferLowWaterMark = writeBufferLowWaterMark;
    }

    public int getWriteBufferHighWaterMark() {
        return writeBufferHighWaterMark;
    }

    public void setWriteBufferHighWaterMark(int writeBufferHighWaterMark) {
        this.writeBufferHighWaterMark = writeBufferHighWaterMark;
    }

    public int getSoBacklog() {
        return soBacklog;
    }

    public void setSoBacklog(int soBacklog) {
        this.soBacklog = soBacklog;
    }

    public boolean isWireLogEnabled() {
        return wireLogEnabled || Boolean.getBoolean(WIRE_LOG_PROPERTY);
    }

    public void setWireLogEnabled(boolean wireLogEnabled) {
        this.wireLogEnabled = wireLogEnabled;
    }

    public boolean isSslEnabled() {
        return sslEnabled;
    }

    public void setSslEnabled(boolean sslEnabled) {
        this.sslEnabled = sslEnabled;
    }

    public boolean isSelfSignedSsl() {
        return selfSignedSsl;
    }

    public void setSelfSignedSsl(boolean selfSignedSsl) {
        this.selfSignedSsl = selfSignedSsl;
    }

    @Nullable
    public String getCertChainPath() {
        return certChainPath;
    }

    public void setCertChainPath(@Nullable String certChainPath) {
        this.certChainPath = certChainPath;
    }

    @Nullable
    public String getPrivateKeyPath() {
        return privateKeyPath;
    }

    public void setPrivateKeyPath(@Nullable String privateKeyPath) {
        this.privateKeyPath = privateKeyPath;
    }

    /**
     * 构建可选服务端 {@link SslContext}；未开启 TLS 时返回 {@code null}。
     */
    @Nullable
    @SuppressWarnings("deprecation")
    public SslContext buildSslContext() throws Exception {
        if (!sslEnabled) {
            return null;
        }
        String certPath = this.certChainPath;
        String keyPath = this.privateKeyPath;
        if (certPath != null && !certPath.isBlank() && keyPath != null && !keyPath.isBlank()) {
            File certFile = new File(certPath);
            File keyFile = new File(keyPath);
            log.info("Building Netty Server SslContext from PEM files: cert={}, key={}", certPath, keyPath);
            return SslContextBuilder.forServer(certFile, keyFile).build();
        }
        if (selfSignedSsl) {
            log.warn("Building self-signed Netty Server SslContext (for development/testing only)");
            SelfSignedCertificate ssc = new SelfSignedCertificate();
            return SslContextBuilder.forServer(ssc.certificate(), ssc.privateKey()).build();
        }
        throw new IllegalStateException(
                "sslEnabled=true requires either certChainPath+privateKeyPath or selfSignedSsl=true");
    }
}
