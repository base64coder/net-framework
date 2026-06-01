package com.dtc.core.network.mqtt.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.MqttConnectionManager;
import com.dtc.core.network.mqtt.codec.MqttFrameDecoder;
import com.dtc.core.network.mqtt.message.MqttMessageType;
import com.dtc.core.network.mqtt.session.MqttSessionManager;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MQTT P0 Broker 管道")
class MqttBrokerChannelHandlerTest {

    private MqttConnectHandler connectHandler;
    private MqttBrokerChannelHandler brokerHandler;

    @BeforeEach
    void setUp() {
        connectHandler = new MqttConnectHandler(new MqttConnectionManager(), new MqttSessionManager());
        brokerHandler = new MqttBrokerChannelHandler(connectHandler);
    }

    @Test
    @DisplayName("CONNECT → CONNACK")
    void connectReturnsConnAck() {
        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder(), brokerHandler);
        channel.writeInbound(Unpooled.wrappedBuffer(buildConnectPacket("p0-client")));

        ByteBuf connAck = channel.readOutbound();
        assertNotNull(connAck);
        assertEquals(MqttMessageType.CONNACK.getType(), (connAck.getByte(0) >> 4) & 0x0F);
        assertTrue(connAck.readableBytes() >= 4);
        connAck.release();
    }

    @Test
    @DisplayName("PINGREQ → PINGRESP")
    void pingReturnsPingResp() {
        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder(), brokerHandler);
        channel.writeInbound(Unpooled.wrappedBuffer(new byte[] { (byte) 0xC0, 0x00 }));

        ByteBuf pingResp = channel.readOutbound();
        assertNotNull(pingResp);
        assertEquals(MqttMessageType.PINGRESP.getType(), (pingResp.getByte(0) >> 4) & 0x0F);
        pingResp.release();
    }

    private static byte[] buildConnectPacket(String clientId) {
        byte[] id = clientId.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int rem = 2 + 4 + 2 + 1 + 1 + 2 + id.length;
        ByteBuf buf = Unpooled.buffer();
        buf.writeByte(0x10);
        writeRemainingLength(buf, rem);
        buf.writeShort(4);
        buf.writeBytes("MQTT".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        buf.writeByte(4);
        buf.writeByte(0x02);
        buf.writeByte(0x00);
        buf.writeByte(60);
        buf.writeShort(id.length);
        buf.writeBytes(id);
        byte[] out = new byte[buf.readableBytes()];
        buf.readBytes(out);
        buf.release();
        return out;
    }

    private static void writeRemainingLength(ByteBuf buf, int length) {
        do {
            int digit = length % 128;
            length /= 128;
            if (length > 0) {
                digit |= 0x80;
            }
            buf.writeByte(digit);
        } while (length > 0);
    }
}
