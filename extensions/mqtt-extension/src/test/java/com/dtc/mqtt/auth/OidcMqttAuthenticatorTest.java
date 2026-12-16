package com.dtc.mqtt.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import com.dtc.api.spi.GatewayTokenVerifier;
import com.dtc.core.network.mqtt.auth.MqttAuthResult;
import com.dtc.core.network.mqtt.message.MqttProtocolVersion;
import com.dtc.core.network.mqtt.message.connack.MqttConnAckReturnCode;
import com.dtc.core.network.mqtt.message.connect.Mqtt3Connect;

class OidcMqttAuthenticatorTest {

    @Test
    void acceptsValidCompactJwtWhenVerifierSucceeds() {
        GatewayTokenVerifier verifier = rawToken -> {
            if ("hdr.payload.sig".equals(rawToken)) {
                return Optional.of(new GatewayTokenVerifier.VerifiedPrincipal(
                        1001L,
                        10L,
                        Set.of(1L),
                        "game-app",
                        Set.of("PLAYER"),
                        Set.of("game:play"),
                        Map.of("vip", 3),
                        "unity",
                        "jti-1",
                        "sid-1",
                        Instant.now().getEpochSecond() + 3600));
            }
            return Optional.empty();
        };

        OidcMqttAuthenticator auth = new OidcMqttAuthenticator(verifier);
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "client-1",
                60,
                true,
                "jwt",
                "Bearer hdr.payload.sig".getBytes(StandardCharsets.UTF_8),
                null);

        MqttAuthResult result = auth.authenticate(connect);
        assertTrue(result.accepted());
        assertEquals(MqttConnAckReturnCode.ACCEPTED, result.failureCode());
    }

    @Test
    void rejectsInvalidJwtWithBadUsernameOrPassword() {
        GatewayTokenVerifier verifier = rawToken -> Optional.empty();
        OidcMqttAuthenticator auth = new OidcMqttAuthenticator(verifier);
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "client-2",
                60,
                true,
                "jwt",
                "bad.jwt.token".getBytes(StandardCharsets.UTF_8),
                null);

        MqttAuthResult result = auth.authenticate(connect);
        assertFalse(result.accepted());
        assertEquals(MqttConnAckReturnCode.REFUSED_BAD_USERNAME_OR_PASSWORD, result.failureCode());
    }

    @Test
    void rejectsExpiredJwtWithNotAuthorized() {
        GatewayTokenVerifier verifier = rawToken -> Optional.of(new GatewayTokenVerifier.VerifiedPrincipal(
                1002L,
                null,
                Set.of(),
                "game-app",
                Set.of(),
                Set.of(),
                Map.of(),
                "h5",
                "jti-exp",
                "sid-exp",
                Instant.now().getEpochSecond() - 60));

        OidcMqttAuthenticator auth = new OidcMqttAuthenticator(verifier);
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "client-3",
                60,
                true,
                "jwt",
                "exp.jwt.token".getBytes(StandardCharsets.UTF_8),
                null);

        MqttAuthResult result = auth.authenticate(connect);
        assertFalse(result.accepted());
        assertEquals(MqttConnAckReturnCode.REFUSED_NOT_AUTHORIZED, result.failureCode());
    }

    @Test
    void fallsBackToDefaultAuthenticatorWhenVerifierNotConfigured() {
        OidcMqttAuthenticator auth = new OidcMqttAuthenticator();
        Mqtt3Connect connect = new Mqtt3Connect(
                MqttProtocolVersion.MQTT_3_1_1,
                "legacy-client",
                60,
                true,
                null,
                null,
                null);

        MqttAuthResult result = auth.authenticate(connect);
        assertTrue(result.accepted());
        assertEquals(MqttConnAckReturnCode.ACCEPTED, result.failureCode());
    }

    @Test
    void mqttExtensionReleasesBrokerControlByteBufOnEarlyReturn() {
        com.dtc.mqtt.MqttExtension ext = new com.dtc.mqtt.MqttExtension(
                org.mockito.Mockito.mock(com.dtc.core.network.mqtt.MqttServer.class),
                org.mockito.Mockito.mock(com.dtc.core.network.mqtt.MqttMessageHelper.class),
                org.mockito.Mockito.mock(com.dtc.core.network.mqtt.MqttConnectionManager.class),
                org.mockito.Mockito.mock(com.dtc.core.messaging.NetworkMessageQueue.class),
                org.mockito.Mockito.mock(com.dtc.core.statistics.StatisticsCollector.class));

        io.netty.channel.embedded.EmbeddedChannel ch = new io.netty.channel.embedded.EmbeddedChannel(
                new io.netty.channel.ChannelInboundHandlerAdapter());
        // 0xC0 = PINGREQ (type 12, broker control packet -> early return before queue.publish)
        io.netty.buffer.ByteBuf pingBuf = io.netty.buffer.Unpooled.buffer(2).writeByte(0xC0).writeByte(0x00);

        ext.onMessage(ch.pipeline().firstContext(), pingBuf);
        assertEquals(0, pingBuf.refCnt());
        ch.finishAndReleaseAll();
    }
}
