package com.dtc.core.messaging.udp;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * UDP 网关联机客户端。
 */
public final class UdpGatewayClient implements AutoCloseable {

    private final DatagramSocket socket;
    private final InetSocketAddress server;

    public UdpGatewayClient(String host, int port) throws IOException {
        socket = new DatagramSocket();
        socket.setSoTimeout((int) Duration.ofSeconds(3).toMillis());
        server = new InetSocketAddress(host, port);
    }

    public static boolean isPortOpen(String host, int port) {
        try (UdpGatewayClient client = new UdpGatewayClient(host, port)) {
            client.sendAndReceive("ping");
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public String sendAndReceive(String message) throws IOException {
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        DatagramPacket request = new DatagramPacket(payload, payload.length, server);
        socket.send(request);

        byte[] buf = new byte[4096];
        DatagramPacket response = new DatagramPacket(buf, buf.length);
        try {
            socket.receive(response);
        } catch (SocketTimeoutException e) {
            return null;
        }
        return new String(response.getData(), response.getOffset(), response.getLength(), StandardCharsets.UTF_8);
    }

    @Override
    public void close() {
        socket.close();
    }
}
