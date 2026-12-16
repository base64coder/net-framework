package com.dtc.core.messaging.websocket;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * 纯文本 WebSocket 联机客户端（非 STOMP 帧原样透传）。
 */
public final class WebSocketGatewayClient implements AutoCloseable {

    private final WebSocket webSocket;
    private volatile CompletableFuture<String> nextMessage = new CompletableFuture<>();

    private WebSocketGatewayClient(WebSocket webSocket) {
        this.webSocket = webSocket;
    }

    public static boolean isPortOpen(String host, int port) {
        try (WebSocketGatewayClient client = connect(host, port)) {
            String reply = client.sendAndReceive("ping");
            return reply != null && reply.contains("pong");
        } catch (Exception e) {
            return false;
        }
    }

    public static WebSocketGatewayClient connect(String host, int port) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        CompletableFuture<WebSocket> opened = new CompletableFuture<>();
        WebSocket[] holder = new WebSocket[1];
        WebSocketGatewayClient[] clientHolder = new WebSocketGatewayClient[1];

        client.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .buildAsync(URI.create("ws://" + host + ":" + port + "/"), new WebSocket.Listener() {
                    @Override
                    public void onOpen(WebSocket webSocket) {
                        holder[0] = webSocket;
                        opened.complete(webSocket);
                        webSocket.request(1);
                    }

                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        WebSocketGatewayClient c = clientHolder[0];
                        if (c != null) {
                            CompletableFuture<String> pending = c.nextMessage;
                            if (!pending.isDone()) {
                                pending.complete(data.toString());
                            }
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }

                    @Override
                    public void onError(WebSocket webSocket, Throwable error) {
                        opened.completeExceptionally(error);
                    }
                })
                .join();

        WebSocket ws = opened.get(3, TimeUnit.SECONDS);
        WebSocketGatewayClient gatewayClient = new WebSocketGatewayClient(ws);
        clientHolder[0] = gatewayClient;
        return gatewayClient;
    }

    public String sendAndReceive(String text) throws Exception {
        CompletableFuture<String> replyFuture = new CompletableFuture<>();
        nextMessage = replyFuture;
        webSocket.sendText(text, true).join();
        return replyFuture.get(3, TimeUnit.SECONDS);
    }

    @Override
    public void close() {
        webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "bye").join();
    }
}
