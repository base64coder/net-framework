package com.dtc.core.queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link ShardedDisruptorQueue} 多线程高并发同玩家严格保序与环形槽位零驻留专项单测。
 */
@DisplayName("ShardedDisruptorQueue 分片并发保序与槽位清理测试")
class ShardedDisruptorOrderingTest {

    private record PlayerPacket(String playerId, int seq) {
    }

    @Test
    @DisplayName("100 玩家并发各发 200 条消息：同玩家 0..199 严格单调递增零乱序且消费后槽位引用清空")
    void concurrentHundredPlayersStrictMonotonicOrderingAndSlotClearing() throws Exception {
        final int playerCount = 100;
        final int messagesPerPlayer = 200;
        final int totalMessages = playerCount * messagesPerPlayer;
        final int shardCount = 8;
        final int shardBufferSize = 4096;

        ShardedDisruptorQueue<PlayerPacket> shardedQueue = new ShardedDisruptorQueue<>(
                shardCount,
                shardBufferSize,
                1000L,
                5,
                DisruptorQueue.RejectPolicy.BLOCK);

        Map<String, List<Integer>> receivedPerPlayer = new ConcurrentHashMap<>();
        Map<String, String> consumerThreadPerPlayer = new ConcurrentHashMap<>();
        List<String> threadSwitchViolations = java.util.Collections.synchronizedList(new ArrayList<>());
        CountDownLatch allConsumed = new CountDownLatch(totalMessages);

        shardedQueue.addConsumer((packet, sequence, endOfBatch) -> {
            String currentThread = Thread.currentThread().getName();
            String prevThread = consumerThreadPerPlayer.putIfAbsent(packet.playerId(), currentThread);
            if (prevThread != null && !prevThread.equals(currentThread)) {
                threadSwitchViolations.add(packet.playerId() + " switched from " + prevThread + " to " + currentThread);
            }
            // 由于同一 playerId 严格路由到单一消费者线程，ArrayList 无需加锁也不会出现并发写损坏
            receivedPerPlayer.computeIfAbsent(packet.playerId(), k -> new ArrayList<>(messagesPerPlayer))
                    .add(packet.seq());
            allConsumed.countDown();
        });

        shardedQueue.start();

        int producerPoolSize = 16;
        ExecutorService producers = Executors.newFixedThreadPool(producerPoolSize);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch producersFinished = new CountDownLatch(playerCount);

        try {
            for (int p = 0; p < playerCount; p++) {
                final String playerId = "player-" + p;
                producers.submit(() -> {
                    try {
                        startGate.await();
                        for (int seq = 0; seq < messagesPerPlayer; seq++) {
                            boolean ok = shardedQueue.publish(playerId, new PlayerPacket(playerId, seq));
                            assertTrue(ok, "Publish must succeed for " + playerId + " seq=" + seq);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        producersFinished.countDown();
                    }
                });
            }

            startGate.countDown();
            assertTrue(producersFinished.await(15, TimeUnit.SECONDS), "All producer tasks should finish in time");
            assertTrue(allConsumed.await(15, TimeUnit.SECONDS), "All 20,000 events should be consumed in time");

            assertTrue(threadSwitchViolations.isEmpty(),
                    "Same player must always be consumed by the exact same shard thread: " + threadSwitchViolations);
            assertEquals(playerCount, receivedPerPlayer.size(), "All 100 players must have consumed sequences");

            for (int p = 0; p < playerCount; p++) {
                String playerId = "player-" + p;
                List<Integer> seqs = receivedPerPlayer.get(playerId);
                assertEquals(messagesPerPlayer, seqs.size(), "Message count mismatch for " + playerId);
                for (int expected = 0; expected < messagesPerPlayer; expected++) {
                    assertEquals(expected, seqs.get(expected),
                            "Out-of-order sequence for " + playerId + " at index " + expected);
                }
            }

            DisruptorQueue.QueueStatus aggregated = shardedQueue.getStatus();
            assertEquals(totalMessages, aggregated.getSuccessCount());
            assertEquals(0L, aggregated.getRejectedCount());

            // 停止队列确保所有事件处理器完成 finally { event.clear(); } 后，校验所有分片槽位引用均已置空
            shardedQueue.shutdown();
            for (int s = 0; s < shardCount; s++) {
                DisruptorQueue<PlayerPacket> shard = shardedQueue.getShard(s);
                for (int slot = 0; slot < shardBufferSize; slot++) {
                    assertNull(shard.peekSlotData(slot),
                            "RingBuffer slot reference must be cleared after consumption (shard=" + s + ", slot=" + slot + ")");
                }
            }
        } finally {
            producers.shutdownNow();
            shardedQueue.shutdown();
        }
    }
}
