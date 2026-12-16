package com.dtc.net.cluster.rpc.stream;

import com.dtc.net.cluster.rpc.proto.DownstreamEnvelope;

@FunctionalInterface
public interface DownstreamEnvelopeHandler {
    void onDownstream(DownstreamEnvelope envelope);
}
