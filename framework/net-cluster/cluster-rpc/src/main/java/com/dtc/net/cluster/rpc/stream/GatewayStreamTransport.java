package com.dtc.net.cluster.rpc.stream;

import com.dtc.net.cluster.rpc.proto.UpstreamEnvelope;

public interface GatewayStreamTransport {
    boolean sendUpstream(String targetHost, int targetPort, UpstreamEnvelope envelope);
    void registerDownstreamHandler(DownstreamEnvelopeHandler handler);
}
