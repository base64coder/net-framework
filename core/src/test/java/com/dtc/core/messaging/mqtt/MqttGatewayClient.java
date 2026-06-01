package com.dtc.core.messaging.mqtt;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import com.dtc.core.network.mqtt.codec.Mqtt3Decoder;
import com.dtc.core.network.mqtt.message.MqttMessage;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.MqttQoS;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;
import com.dtc.core.network.mqtt.message.ping.Mqtt3PingReq;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubAck;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubComp;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRec;
import com.dtc.core.network.mqtt.message.publish.Mqtt3PubRel;
import com.dtc.core.network.mqtt.message.publish.Mqtt3Publish;
import com.dtc.core.network.mqtt.message.subscribe.Mqtt3Subscribe;
import com.dtc.core.network.mqtt.message.suback.Mqtt3SubAck;

import io.netty.buffer.Unpooled;

/**
 * MQTT 3.1.1 联机客户端（CONNECT / PING / PUBLISH / QoS1/2 / Retain）。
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
        connect("live-test-client");
    }

    public void connect(String clientId) throws IOException {
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                clientId,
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

    public void subscribe(String topic) throws IOException {
        subscribe(topic, 1);
    }

    public void subscribe(String topic, int packetId) throws IOException {
        subscribe(topic, MqttQoS.AT_MOST_ONCE, packetId);
    }

    public void subscribe(String topic, MqttQoS qos, int packetId) throws IOException {
        Mqtt3Subscribe subscribe = new Mqtt3Subscribe(packetId, List.of(
                new Mqtt3Subscribe.SubscriptionRequest(topic, qos)));
        writeFrame(subscribe.encode());
        MqttMessage ack = readMessage();
        if (ack == null || ack.getMessageType() != MqttMessageType.SUBACK) {
            throw new IOException("expected SUBACK, got " + ack);
        }
        if (ack instanceof Mqtt3SubAck subAck) {
            for (MqttQoS granted : subAck.getGrantedQosLevels()) {
                if (granted == MqttQoS.FAILURE) {
                    throw new IOException("subscribe failed for " + topic);
                }
            }
        }
    }

    public Mqtt3Publish readPublish() throws IOException {
        MqttMessage msg = readMessage();
        if (msg instanceof Mqtt3Publish publish) {
            return publish;
        }
        throw new IOException("expected PUBLISH, got " + msg);
    }

    public void ping() throws IOException {
        writeFrame(new Mqtt3PingReq().encode());
        MqttMessage resp = readMessage();
        if (resp == null || resp.getMessageType() != MqttMessageType.PINGRESP) {
            throw new IOException("expected PINGRESP, got " + resp);
        }
    }

    public void publish(String topic, String payload) throws IOException {
        publish(topic, payload, MqttQoS.AT_MOST_ONCE, false, 0);
    }

    public void publish(String topic, String payload, MqttQoS qos, boolean retain, int packetId) throws IOException {
        Mqtt3Publish publish = new Mqtt3Publish(
                topic,
                payload.getBytes(StandardCharsets.UTF_8),
                qos,
                retain,
                false,
                qos == MqttQoS.AT_MOST_ONCE ? 0 : packetId);
        writeFrame(publish.encode());
    }

    public void publishRetain(String topic, String payload) throws IOException {
        publish(topic, payload, MqttQoS.AT_MOST_ONCE, true, 0);
    }

    public void expectPubAck(int packetId) throws IOException {
        MqttMessage msg = readMessage();
        if (!(msg instanceof Mqtt3PubAck pubAck)) {
            throw new IOException("expected PUBACK, got " + msg);
        }
        if (pubAck.getPacketIdentifier() != packetId) {
            throw new IOException("expected PUBACK packetId=" + packetId + ", got " + pubAck.getPacketIdentifier());
        }
    }

    public void completePublisherQoS2(int packetId) throws IOException {
        MqttMessage msg = readMessage();
        if (!(msg instanceof Mqtt3PubRec pubRec)) {
            throw new IOException("expected PUBREC, got " + msg);
        }
        if (pubRec.getPacketIdentifier() != packetId) {
            throw new IOException("expected PUBREC packetId=" + packetId + ", got " + pubRec.getPacketIdentifier());
        }
        writeFrame(new Mqtt3PubRel(packetId).encode());
        msg = readMessage();
        if (!(msg instanceof Mqtt3PubComp pubComp)) {
            throw new IOException("expected PUBCOMP, got " + msg);
        }
        if (pubComp.getPacketIdentifier() != packetId) {
            throw new IOException("expected PUBCOMP packetId=" + packetId + ", got " + pubComp.getPacketIdentifier());
        }
    }

    public Mqtt3Publish readPublishQoS1() throws IOException {
        Mqtt3Publish publish = readPublish();
        if (publish.getQos() != MqttQoS.AT_LEAST_ONCE) {
            throw new IOException("expected QoS1 PUBLISH, got " + publish.getQos());
        }
        writeFrame(new Mqtt3PubAck(publish.getPacketIdentifier()).encode());
        return publish;
    }

    public Mqtt3Publish readPublishQoS2() throws IOException {
        Mqtt3Publish publish = readPublish();
        if (publish.getQos() != MqttQoS.EXACTLY_ONCE) {
            throw new IOException("expected QoS2 PUBLISH, got " + publish.getQos());
        }
        int packetId = publish.getPacketIdentifier();
        writeFrame(new Mqtt3PubRec(packetId).encode());
        MqttMessage msg = readMessage();
        if (!(msg instanceof Mqtt3PubRel pubRel)) {
            throw new IOException("expected PUBREL, got " + msg);
        }
        if (pubRel.getPacketIdentifier() != packetId) {
            throw new IOException("expected PUBREL packetId=" + packetId + ", got " + pubRel.getPacketIdentifier());
        }
        writeFrame(new Mqtt3PubComp(packetId).encode());
        return publish;
    }

    public MqttMessage readMessage() throws IOException {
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

    private void writeFrame(byte[] frame) throws IOException {
        out.write(frame);
        out.flush();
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
