package com.dtc.core.network.mqtt.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.dtc.core.network.mqtt.codec.MqttFrameDecoder;
import com.dtc.core.network.mqtt.message.MqttMessageType;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

@DisplayName("MQTT P0/P1 Broker 管道")
class MqttBrokerChannelHandlerTest {

    private MqttBrokerChannelHandler brokerHandler;

    @BeforeEach
    void setUp() {
        brokerHandler = MqttBrokerTestSupport.newBrokerStack().brokerHandler();
    }

    @Test
    @DisplayName("CONNECT → CONNACK")
    void connectReturnsConnAck() {
        EmbeddedChannel channel = new EmbeddedChannel(new MqttFrameDecoder(), brokerHandler);
        channel.writeInbound(Unpooled.wrappedBuffer(MqttBrokerTestSupport.buildConnectPacket("p0-client")));

        ByteBuf connAck = channel.readOutbound();
        assertNotNull(connAck);
        assertEquals(MqttMessageType.CONNACK.getType(), (connAck.getByte(0) >> 4) & 0x0F);
        assertEquals(4, connAck.readableBytes());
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
}
