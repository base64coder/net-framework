package com.dtc.core.messaging.custom;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Custom 协议联机客户端：外层 4B 长度（Netty LengthFieldPrepender）+ 内层 DefaultCustomCodec（4B + UTF-8 JSON）。
 */
public final class CustomFramingClient implements AutoCloseable {

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;

    public CustomFramingClient(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), (int) Duration.ofSeconds(3).toMillis());
        socket.setSoTimeout((int) Duration.ofSeconds(5).toMillis());
        in = socket.getInputStream();
        out = socket.getOutputStream();
    }

    public static boolean isPortOpen(String host, int port) {
        try (CustomFramingClient client = new CustomFramingClient(host, port)) {
            String reply = client.sendJson("{\"type\":\"HELLO\",\"data\":\"probe\"}");
            return reply != null && reply.contains("Hello");
        } catch (IOException e) {
            return false;
        }
    }

    public String sendJson(String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream codecPayload = new ByteArrayOutputStream(body.length + 4);
        codecPayload.write((body.length >>> 24) & 0xFF);
        codecPayload.write((body.length >>> 16) & 0xFF);
        codecPayload.write((body.length >>> 8) & 0xFF);
        codecPayload.write(body.length & 0xFF);
        codecPayload.write(body);

        byte[] appFrame = codecPayload.toByteArray();
        out.write((appFrame.length >>> 24) & 0xFF);
        out.write((appFrame.length >>> 16) & 0xFF);
        out.write((appFrame.length >>> 8) & 0xFF);
        out.write(appFrame.length & 0xFF);
        out.write(appFrame);
        out.flush();
        return readFramedString();
    }

    public String readFramedString() throws IOException {
        byte[] outer = readFully(in, 4);
        if (outer == null) {
            return null;
        }
        int outerLen = readInt(outer);
        byte[] codecFrame = readFully(in, outerLen);
        if (codecFrame == null || codecFrame.length < 4) {
            return null;
        }
        int innerLen = readInt(codecFrame, 0);
        if (codecFrame.length < 4 + innerLen) {
            return null;
        }
        return new String(codecFrame, 4, innerLen, StandardCharsets.UTF_8);
    }

    private static int readInt(byte[] buf) {
        return readInt(buf, 0);
    }

    private static int readInt(byte[] buf, int offset) {
        return ((buf[offset] & 0xFF) << 24)
                | ((buf[offset + 1] & 0xFF) << 16)
                | ((buf[offset + 2] & 0xFF) << 8)
                | (buf[offset + 3] & 0xFF);
    }

    private static byte[] readFully(InputStream in, int length) throws IOException {
        byte[] buf = new byte[length];
        int read = 0;
        while (read < length) {
            int n = in.read(buf, read, length - read);
            if (n < 0) {
                return read == 0 ? null : buf;
            }
            read += n;
        }
        return buf;
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
