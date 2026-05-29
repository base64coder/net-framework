package com.dtc.core.network.exception;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.messaging.NetworkMessageEvent;
import com.dtc.core.network.RequestEntity;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.network.response.ResponseEnvelopeSupport;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 多协议消息异常与响应收尾：从 {@link NetworkMessageEvent} 构建 {@link RequestEntity}，
 * 统一识别 {@link ApiException} 并走 i18n + ApiResponse 信封。
 */
@Singleton
public class NetworkMessageExceptionSupport {

    private final ResponseEnvelopeSupport responseEnvelopeSupport;

    @Inject
    public NetworkMessageExceptionSupport(@NotNull ResponseEnvelopeSupport responseEnvelopeSupport) {
        this.responseEnvelopeSupport = responseEnvelopeSupport;
    }

    @NotNull
    public RequestEntity<String> requestFromEvent(@NotNull NetworkMessageEvent event) {
        String protocol = event.getProtocolType() != null ? event.getProtocolType() : "UNKNOWN";
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("eventId", event.getEventId());
        if (event.getSourceAddress() != null) {
            attrs.put("sourceAddress", event.getSourceAddress());
        }
        return new RequestEntity.Builder<String>()
                .protocol(protocol)
                .path("/")
                .clientId(event.getClientId())
                .headers(new HashMap<>())
                .protocolAttributes(attrs)
                .timestamp(event.getTimestamp() > 0 ? event.getTimestamp() : System.currentTimeMillis())
                .build();
    }

    @NotNull
    public ResponseEntity<String> handleThrowable(@NotNull NetworkMessageEvent event, @NotNull Throwable ex) {
        return responseEnvelopeSupport.handleException(requestFromEvent(event),
                com.dtc.core.network.netty.ChannelExceptions.rootCause(ex));
    }

    @NotNull
    public byte[] toErrorPayload(@NotNull String protocol, @NotNull Throwable ex) {
        return toErrorPayload(
                NetworkMessageEvent.builder().protocolType(protocol).build(),
                ex);
    }

    @NotNull
    public byte[] toErrorPayload(@NotNull NetworkMessageEvent event, @NotNull Throwable ex) {
        ResponseEntity<String> response = handleThrowable(event, ex);
        String body = response.getBody();
        if (body != null && !body.isEmpty()) {
            return body.getBytes(StandardCharsets.UTF_8);
        }
        return ("{\"code\":" + response.getBusinessCode()
                + ",\"msg\":\"" + response.getMessage()
                + "\",\"data\":null}").getBytes(StandardCharsets.UTF_8);
    }

    @Nullable
    public static ApiException asApiException(@Nullable Throwable ex) {
        if (ex == null) {
            return null;
        }
        Throwable root = com.dtc.core.network.netty.ChannelExceptions.rootCause(ex);
        return root instanceof ApiException api ? api : null;
    }
}
