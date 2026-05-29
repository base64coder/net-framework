package com.dtc.core.messaging.tcp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.dtc.core.network.tcp.TcpFraming;

/**
 * Java 版 TCP 网关客户端（对齐 {@code testTcp.py} 的帧格式）。
 */
public final class TcpFramingClient implements AutoCloseable {

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;

    public TcpFramingClient(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), (int) Duration.ofSeconds(3).toMillis());
        socket.setTcpNoDelay(true);
        in = socket.getInputStream();
        out = socket.getOutputStream();
    }

    public static boolean isPortOpen(String host, int port) {
        try (TcpFramingClient client = new TcpFramingClient(host, port)) {
            client.drainWelcome();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public TcpFrame recvFrame() throws IOException {
        byte[] header = readFully(in, 4);
        if (header == null) {
            return null;
        }
        int length = ((header[0] & 0xFF) << 24)
                | ((header[1] & 0xFF) << 16)
                | ((header[2] & 0xFF) << 8)
                | (header[3] & 0xFF);
        byte[] payload = readFully(in, length);
        if (payload == null || payload.length == 0) {
            return new TcpFrame((byte) 0, "");
        }
        byte type = payload[0];
        String body = payload.length > 1
                ? new String(payload, 1, payload.length - 1, StandardCharsets.UTF_8)
                : "";
        return new TcpFrame(type, body);
    }

    public void sendData(String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        byte[] appPayload = new byte[1 + body.length];
        appPayload[0] = TcpFraming.TYPE_DATA;
        System.arraycopy(body, 0, appPayload, 1, body.length);
        writeLengthPrefixed(appPayload);
    }

    public void sendHeartbeat() throws IOException {
        writeLengthPrefixed(new byte[] {TcpFraming.TYPE_HEARTBEAT});
    }

    public TcpFrame sendDataAndRecv(String text) throws IOException {
        sendData(text);
        return recvFrame();
    }

    /** 连接后首帧多为 welcome，先 drain 再发业务命令。 */
    public TcpFrame drainWelcome() throws IOException {
        return recvFrame();
    }

    private void writeLengthPrefixed(byte[] appPayload) throws IOException {
        int len = appPayload.length;
        out.write(new byte[] {
                (byte) (len >>> 24),
                (byte) (len >>> 16),
                (byte) (len >>> 8),
                (byte) len
        });
        out.write(appPayload);
        out.flush();
    }

    private static byte[] readFully(InputStream input, int n) throws IOException {
        byte[] buf = new byte[n];
        int off = 0;
        while (off < n) {
            int read = input.read(buf, off, n - off);
            if (read < 0) {
                return off == 0 ? null : buf;
            }
            off += read;
        }
        return buf;
    }

    @Override
    public void close() throws IOException {
        try {
            socket.shutdownOutput();
        } catch (IOException ignored) {
            // peer may already be closed
        }
        socket.close();
    }

    public record TcpFrame(byte type, String body) {
        public boolean isData() {
            return type == TcpFraming.TYPE_DATA;
        }

        public boolean isHeartbeat() {
            return type == TcpFraming.TYPE_HEARTBEAT;
        }

        public boolean isError() {
            return type == TcpFraming.TYPE_ERROR;
        }
    }
}
