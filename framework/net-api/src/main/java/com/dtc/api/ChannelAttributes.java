package com.dtc.api;

import io.netty.util.AttributeKey;

public final class ChannelAttributes {
    public static final AttributeKey<String> CLIENT_ID = AttributeKey.valueOf("dtc.channel.clientId");
    public static final AttributeKey<Long> USER_ID = AttributeKey.valueOf("dtc.channel.userId");
    public static final AttributeKey<String> SESSION_ID = AttributeKey.valueOf("dtc.channel.sessionId");

    private ChannelAttributes() {}
}
