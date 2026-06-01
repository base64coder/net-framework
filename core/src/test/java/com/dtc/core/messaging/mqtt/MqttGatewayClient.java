package com.dtc.core.messaging.mqtt;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;

import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1.1 联机客户端（CONNECT / PING / PUBLISH）。
 */
public final class MqttGatewayClient implements AutoCloseable {

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;

    public MqttGatewayClient(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), (int) Duration.ofSeconds(3).toMillis());
        socket.setSoTimeout((int) Duration.ofSeconds(3).toMillis());
        in = socket.getInputStream();
        out = socket.getOutputStream();
    }

    public static boolean isPortOpen(String host, int port) {
        try (MqttGatewayClient client = new MqttGatewayClient(host, port)) {
            client.connect();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public void connect() throws IOException {
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "live-test-client",
                60,
                true,
                null,
                null,
                null);
        writeFrame(connect.encode());
        MqttMessage ack = readMessage();
        if (ack == null || ack.getMessageType() != MqttMessageType.CONNACK) {
            throw new IOException("expected CONNACK, got " + ack);
        }
    }

    public void ping() throws IOException {
        writeFrame(new Mqtt3PingReq().encode());
        MqttMessage resp = readMessage();
        if (resp == null || resp.getMessageType() != MqttMessageType.PINGRESP) {
            throw new IOException("expected PINGRESP, got " + resp);
        }
    }

    public void publish(String topic, String payload) throws IOException {
        Mqtt3Publish publish = new Mqtt3Publish(
                topic,
                payload.getBytes(StandardCharsets.UTF_8),
                MqttQoS.AT_MOST_ONCE,
                false,
                false,
                0);
        writeFrame(publish.encode());
    }

    private void writeFrame(byte[] frame) throws IOException {
        out.write(frame);
        out.flush();
    }

    private MqttMessage readMessage() throws IOException {
        byte[] header = readFully(in, 1);
        if (header == null) {
            return null;
        }
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(header[0]);
        int remainingLength = 0;
        int multiplier = 1;
        while (true) {
            byte[] digitBuf = readFully(in, 1);
            if (digitBuf == null) {
                return null;
            }
            frame.write(digitBuf[0]);
            int digit = digitBuf[0] & 0xFF;
            remainingLength += (digit & 0x7F) * multiplier;
            if ((digit & 0x80) == 0) {
                break;
            }
            multiplier *= 128;
        }
        byte[] remaining = readFully(in, remainingLength);
        if (remaining == null) {
            return null;
        }
        frame.write(remaining);
        return Mqtt3Decoder.decode(Unpooled.wrappedBuffer(frame.toByteArray()));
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
