package com.dtc.gateway.protocol;

/**
 * 网关二进制协议与安全守卫异常。
 */
public class GatewayProtocolException extends RuntimeException {

    public static final int ERR_MALFORMED_PACKET = 4001;
    public static final int ERR_ZIP_BOMB = 4002;
    public static final int ERR_REPLAY_SEQ = 4003;
    public static final int ERR_RATE_LIMITED = 4029;
    public static final int ERR_UNAUTHORIZED = 4401;
    public static final int ERR_FORBIDDEN_ABAC = 4403;
    public static final int ERR_KICKED_CONFLICT = 4409;
    public static final int ERR_BANNED_REVOKED = 4410;
    public static final int ERR_BACKEND_UNAVAILABLE = 5503;

    private final int errorCode;

    public GatewayProtocolException(int errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public GatewayProtocolException(int errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public int getErrorCode() {
        return errorCode;
    }
}
