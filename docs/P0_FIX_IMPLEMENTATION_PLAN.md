# P0 级别问题修复实施方案

本文档提供 P0 级别问题的详细修复方案和代码实现。

---

## 1. 统一 IoC 容器实现

### 问题分析

当前存在三套 IoC 容器：

- `core/framework/ioc` - 自研容器（未使用）
- `net-framework/net-beans` - 自研容器（部分使用）
- `core/bootstrap/ioc/IoCContainerFactory` - Google Guice（实际使用）

### 修复方案

**方案 A：统一使用 Guice（推荐）**

- 优点：成熟稳定、性能好、社区支持
- 缺点：增加外部依赖

**方案 B：统一使用自研容器**

- 优点：无外部依赖、可控性强
- 缺点：需要完善功能、维护成本高

**推荐采用方案 A**，因为：

1. 项目已引入 Guice 依赖
2. 核心模块已使用 Guice
3. 自研容器功能不完整

### 实施步骤

#### 步骤 1：移除未使用的 IoC 容器实现

```bash
# 删除core模块中的自研IoC容器（如果确认未使用）
# 保留net-framework中的实现作为备选
```

#### 步骤 2：统一使用 Guice

确保所有模块都通过 `IoCContainerFactory` 获取 `Injector`：

```java
// 统一入口
Injector injector = IoCContainerFactory.bootstrapInjector(configuration);
```

#### 步骤 3：迁移 net-framework 模块到 Guice

如果 `net-framework` 模块需要独立容器，可以：

```java
// 创建独立的Guice模块
public class NetFrameworkModule extends AbstractModule {
    @Override
    protected void configure() {
        // 绑定net-framework相关组件
    }
}

// 在IoCContainerFactory中集成
modules.add(new NetFrameworkModule());
```

---

## 2. 实现 Disruptor 背压处理

### 问题分析

当前 `DisruptorQueue.publish()` 使用 `ringBuffer.next()` 会无限阻塞，缺少：

- 超时机制
- 拒绝策略
- 背压监控

### 修复方案

#### 方案 1：使用 tryNext() + 超时重试

```java
package com.dtc.core.queue;

import com.dtc.api.annotations.NotNull;
import com.lmax.disruptor.*;
import com.lmax.disruptor.dsl.Disruptor;
import com.lmax.disruptor.dsl.ProducerType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.inject.Singleton;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Disruptor 队列实现（修复版）
 * 添加背压处理和拒绝策略
 */
@Singleton
public class DisruptorQueue<T> {
    private static final Logger log = LoggerFactory.getLogger(DisruptorQueue.class);
    private static final int DEFAULT_BUFFER_SIZE = 1024 * 1024; // 1M
    private static final long DEFAULT_PUBLISH_TIMEOUT_MS = 100; // 100ms超时
    private static final int DEFAULT_MAX_RETRIES = 3; // 最大重试次数

    private final Disruptor<QueueEvent<T>> disruptor;
    private final RingBuffer<QueueEvent<T>> ringBuffer;
    private final AtomicBoolean started = new AtomicBoolean(false);

    // 背压监控指标
    private final AtomicLong rejectedCount = new AtomicLong(0);
    private final AtomicLong timeoutCount = new AtomicLong(0);
    private final AtomicLong successCount = new AtomicLong(0);

    // 配置参数
    private final long publishTimeoutMs;
    private final int maxRetries;
    private final RejectPolicy rejectPolicy;

    public enum RejectPolicy {
        BLOCK,      // 阻塞等待（默认，兼容旧行为）
        FAIL_FAST,  // 快速失败
        RETRY,      // 重试
        DROP        // 丢弃消息
    }

    public DisruptorQueue() {
        this(DEFAULT_BUFFER_SIZE, DEFAULT_PUBLISH_TIMEOUT_MS, DEFAULT_MAX_RETRIES, RejectPolicy.RETRY);
    }

    public DisruptorQueue(int bufferSize, long publishTimeoutMs, int maxRetries, RejectPolicy rejectPolicy) {
        this.publishTimeoutMs = publishTimeoutMs;
        this.maxRetries = maxRetries;
        this.rejectPolicy = rejectPolicy;

        QueueEventFactory<T> eventFactory = new QueueEventFactory<>();
        Executor executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "DisruptorQueue-Worker");
            t.setDaemon(true);
            return t;
        });

        this.disruptor = new Disruptor<>(eventFactory, bufferSize, executor,
                ProducerType.MULTI, new YieldingWaitStrategy());
        this.ringBuffer = disruptor.getRingBuffer();
    }

    /**
     * 发布消息到队列（带背压处理）
     *
     * @param data 要发布的数据
     * @return 是否发布成功
     */
    public boolean publish(@NotNull T data) {
        return publish(data, publishTimeoutMs);
    }

    /**
     * 发布消息到队列（带超时）
     *
     * @param data 要发布的数据
     * @param timeoutMs 超时时间（毫秒）
     * @return 是否发布成功
     */
    public boolean publish(@NotNull T data, long timeoutMs) {
        if (!started.get()) {
            log.warn("Queue is not started, cannot publish message");
            return false;
        }

        long startTime = System.currentTimeMillis();
        int retries = 0;

        while (retries < maxRetries) {
            try {
                // 尝试获取序列号（非阻塞）
                long sequence = ringBuffer.tryNext();

                if (sequence >= 0) {
                    // 成功获取序列号
                    try {
                        QueueEvent<T> event = ringBuffer.get(sequence);
                        event.setData(data);
                        event.setTimestamp(System.currentTimeMillis());
                    } finally {
                        ringBuffer.publish(sequence);
                    }
                    successCount.incrementAndGet();
                    return true;
                }

                // 队列已满，根据策略处理
                long elapsed = System.currentTimeMillis() - startTime;
                if (elapsed >= timeoutMs) {
                    timeoutCount.incrementAndGet();
                    return handleReject(data, "Timeout after " + elapsed + "ms");
                }

                // 根据拒绝策略处理
                switch (rejectPolicy) {
                    case BLOCK:
                        // 阻塞等待（兼容旧行为）
                        try {
                            sequence = ringBuffer.next();
                            QueueEvent<T> event = ringBuffer.get(sequence);
                            event.setData(data);
                            event.setTimestamp(System.currentTimeMillis());
                            ringBuffer.publish(sequence);
                            successCount.incrementAndGet();
                            return true;
                        } catch (Exception e) {
                            log.error("Failed to publish message (blocking mode)", e);
                            return false;
                        }

                    case FAIL_FAST:
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, rejecting message (fail-fast policy)");
                        return false;

                    case RETRY:
                        // 短暂休眠后重试
                        retries++;
                        if (retries < maxRetries) {
                            try {
                                Thread.sleep(1); // 1ms后重试
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return false;
                            }
                        }
                        break;

                    case DROP:
                        rejectedCount.incrementAndGet();
                        log.warn("Queue is full, dropping message (drop policy)");
                        return false;
                }

            } catch (InsufficientCapacityException e) {
                // Disruptor抛出容量不足异常
                long elapsed = System.currentTimeMillis() - startTime;
                if (elapsed >= timeoutMs) {
                    timeoutCount.incrementAndGet();
                    return handleReject(data, "Timeout: " + e.getMessage());
                }

                if (rejectPolicy == RejectPolicy.RETRY && retries < maxRetries) {
                    retries++;
                    try {
                        Thread.sleep(1);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                } else {
                    return handleReject(data, "Insufficient capacity: " + e.getMessage());
                }
            } catch (Exception e) {
                log.error("Failed to publish message to queue", e);
                return false;
            }
        }

        // 重试次数用尽
        rejectedCount.incrementAndGet();
        log.warn("Failed to publish message after {} retries", maxRetries);
        return false;
    }

    /**
     * 处理拒绝策略
     */
    private boolean handleReject(@NotNull T data, String reason) {
        rejectedCount.incrementAndGet();
        log.warn("Message rejected: {}. Policy: {}", reason, rejectPolicy);

        switch (rejectPolicy) {
            case FAIL_FAST:
            case DROP:
                return false;
            case RETRY:
                // 如果还有重试机会，返回false让调用者决定
                return false;
            case BLOCK:
                // 不应该到这里
                return false;
            default:
                return false;
        }
    }

    /**
     * 获取队列状态（包含背压指标）
     */
    @NotNull
    public QueueStatus getStatus() {
        return new QueueStatus(
            started.get(),
            ringBuffer.getBufferSize(),
            ringBuffer.remainingCapacity(),
            ringBuffer.getCursor(),
            successCount.get(),
            rejectedCount.get(),
            timeoutCount.get()
        );
    }

    // ... 其他方法保持不变 ...

    /**
     * 队列状态（扩展版）
     */
    public static class QueueStatus {
        private final boolean started;
        private final int bufferSize;
        private final long remainingCapacity;
        private final long cursor;
        private final long successCount;
        private final long rejectedCount;
        private final long timeoutCount;

        public QueueStatus(boolean started, int bufferSize, long remainingCapacity,
                          long cursor, long successCount, long rejectedCount, long timeoutCount) {
            this.started = started;
            this.bufferSize = bufferSize;
            this.remainingCapacity = remainingCapacity;
            this.cursor = cursor;
            this.successCount = successCount;
            this.rejectedCount = rejectedCount;
            this.timeoutCount = timeoutCount;
        }

        // Getters...
        public boolean isStarted() { return started; }
        public int getBufferSize() { return bufferSize; }
        public long getRemainingCapacity() { return remainingCapacity; }
        public long getCursor() { return cursor; }
        public long getSuccessCount() { return successCount; }
        public long getRejectedCount() { return rejectedCount; }
        public long getTimeoutCount() { return timeoutCount; }

        // 计算队列使用率
        public double getUsageRate() {
            return 1.0 - ((double) remainingCapacity / bufferSize);
        }

        // 计算拒绝率
        public double getRejectRate() {
            long total = successCount + rejectedCount;
            return total > 0 ? (double) rejectedCount / total : 0.0;
        }

        @Override
        public String toString() {
            return String.format(
                "QueueStatus{started=%s, bufferSize=%d, remaining=%d, cursor=%d, " +
                "success=%d, rejected=%d, timeout=%d, usageRate=%.2f%%, rejectRate=%.2f%%}",
                started, bufferSize, remainingCapacity, cursor,
                successCount, rejectedCount, timeoutCount,
                getUsageRate() * 100, getRejectRate() * 100
            );
        }
    }
}
```

#### 方案 2：使用 BlockingWaitStrategy（备选）

如果希望保持阻塞行为但添加超时，可以使用：

```java
// 使用BlockingWaitStrategy + 超时
this.disruptor = new Disruptor<>(eventFactory, bufferSize, executor,
        ProducerType.MULTI, new BlockingWaitStrategy());
```

---

## 3. 完善分布式事务 - 实现 RPC 拦截器

### 问题分析

当前 `checkIfHasRemoteCall()` 总是返回 false，无法检测 RPC 调用。

### 修复方案

#### 步骤 1：创建 RPC 调用标记上下文

```java
package com.dtc.core.persistence.transaction.distributed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * RPC调用标记上下文
 * 用于标记当前事务中是否有RPC调用
 */
public class RpcCallContext {
    private static final Logger log = LoggerFactory.getLogger(RpcCallContext.class);
    private static final ThreadLocal<Boolean> HAS_RPC_CALL = new ThreadLocal<>();
    private static final ThreadLocal<Integer> RPC_CALL_COUNT = new ThreadLocal<>();

    /**
     * 标记有RPC调用
     */
    public static void markRpcCall() {
        HAS_RPC_CALL.set(true);
        RPC_CALL_COUNT.set(RPC_CALL_COUNT.get() == null ? 1 : RPC_CALL_COUNT.get() + 1);
        log.debug("Marked RPC call, total count: {}", RPC_CALL_COUNT.get());
    }

    /**
     * 检查是否有RPC调用
     */
    public static boolean hasRpcCall() {
        Boolean hasCall = HAS_RPC_CALL.get();
        return hasCall != null && hasCall;
    }

    /**
     * 获取RPC调用次数
     */
    public static int getRpcCallCount() {
        Integer count = RPC_CALL_COUNT.get();
        return count == null ? 0 : count;
    }

    /**
     * 清除RPC调用标记（在事务结束时调用）
     */
    public static void clear() {
        HAS_RPC_CALL.remove();
        RPC_CALL_COUNT.remove();
    }

    /**
     * 重置计数器（用于嵌套事务）
     */
    public static void reset() {
        HAS_RPC_CALL.set(false);
        RPC_CALL_COUNT.set(0);
    }
}
```

#### 步骤 2：修改 RPC 调用处理器，添加标记

```java
// 修改 net-cluster/cluster-rpc/src/main/java/com/dtc/net/cluster/rpc/RpcReferenceBeanPostProcessor.java

package com.dtc.net.cluster.rpc;

import com.dtc.core.persistence.transaction.distributed.RpcCallContext;
// ... 其他imports

public class RpcReferenceBeanPostProcessor implements BeanPostProcessor {
    // ... 现有代码 ...

    private class RpcInvocationHandler implements InvocationHandler {
        // ... 现有代码 ...

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (Object.class.equals(method.getDeclaringClass())) {
                return method.invoke(this, args);
            }

            // ✅ 标记有RPC调用
            RpcCallContext.markRpcCall();

            String serviceName = reference.name().isEmpty() ? interfaceClass.getName() : reference.name();

            // 1. Service Discovery
            List<ServiceInstance> instances = discoveryProvider.get().getInstances(serviceName).get(5, TimeUnit.SECONDS);
            if (instances == null || instances.isEmpty()) {
                throw new RuntimeException("No available providers for service: " + serviceName);
            }

            // 2. Construct Request
            RpcRequest.Builder requestBuilder = RpcRequest.newBuilder()
                    .setRequestId(UUID.randomUUID().toString())
                    .setServiceName(serviceName)
                    .setMethodName(method.getName())
                    .setArguments(ByteString.copyFrom(serialize(args)))
                    .setTimeout(reference.timeout());

            // 注入分布式事务XID（如果存在）
            String xid = TransactionContext.getXID();
            if (xid != null) {
                requestBuilder.putAttachments("X-Transaction-XID", xid);
                log.debug("Propagating transaction XID: {} to RPC call: {}", xid, serviceName);
            }

            // 注入 attachments (context)
            if (RpcContext.getContext().getAttachments() != null) {
                requestBuilder.putAllAttachments(RpcContext.getContext().getAttachments());
            }

            RpcRequest request = requestBuilder.build();

            // 3. Service Routing
            List<ServiceInstance> routedInstances = router.route(instances, request);
            if (routedInstances == null || routedInstances.isEmpty()) {
                throw new RuntimeException("No providers available after routing for service: " + serviceName);
            }

            // 4. Load Balance
            ServiceInstance instance = loadBalancerProvider.get().select(routedInstances, request);
            if (instance == null) {
                throw new RuntimeException("Load balancer returned null for service: " + serviceName);
            }

            // 5. Send Request
            RpcResponse response = rpcClientProvider.get()
                    .send(instance.getHost(), instance.getPort(), request)
                    .get(reference.timeout(), TimeUnit.MILLISECONDS);

            // 6. Handle Response
            if (response.getStatus() != 0) {
                throw new RuntimeException("RPC error: " + response.getErrorMessage());
            }

            return deserialize(response.getResult().toByteArray());
        }
    }
}
```

#### 步骤 3：修改 SmartTransactionInterceptor

```java
// 修改 core/src/main/java/com/dtc/core/persistence/transaction/SmartTransactionInterceptor.java

package com.dtc.core.persistence.transaction;

import com.dtc.core.persistence.transaction.distributed.RpcCallContext;
// ... 其他imports

public class SmartTransactionInterceptor implements MethodInterceptor {
    // ... 现有代码 ...

    /**
     * 处理分布式事务
     */
    private Object handleDistributedTransaction(MethodInvocation invocation, DistributedTransactional annotation) throws Throwable {
        String existingXid = TransactionContext.getXID();

        // 检查传播行为
        com.dtc.annotations.transaction.DistributedTransactional.Propagation propagation = annotation.propagation();
        if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRED && existingXid != null) {
            log.debug("Joining existing global transaction: {}", existingXid);
            return handleAsBranchTransaction(invocation, existingXid);
        }

        if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRES_NEW && existingXid != null) {
            log.debug("Suspending existing transaction: {} and creating new global transaction", existingXid);
            TransactionContext.clear();
        }

        // 重置RPC调用标记
        RpcCallContext.reset();

        // 开启新的全局事务
        String xid = globalTransactionManager.begin();
        TransactionContext.setXID(xid);
        log.info("Began global transaction: {}", xid);

        try {
            Object result = invocation.proceed();

            // ✅ 检查是否有实际的远程调用
            boolean hasRemoteCall = RpcCallContext.hasRpcCall();
            int rpcCallCount = RpcCallContext.getRpcCallCount();

            log.debug("Transaction {} has {} RPC calls", xid, rpcCallCount);

            if (hasRemoteCall) {
                // 有远程调用，提交全局事务
                globalTransactionManager.commit(xid);
                log.info("Committed global transaction: {} (with {} RPC calls)", xid, rpcCallCount);
            } else {
                // 只有本地操作，降级为本地事务提交
                log.debug("No remote calls detected, downgrading to local transaction for: {}", xid);
                // 取消全局事务记录
                globalTransactionManager.rollback(xid);
            }

            return result;
        } catch (Throwable t) {
            // 检查是否需要回滚
            if (shouldRollback(t, annotation)) {
                globalTransactionManager.rollback(xid);
                log.error("Rolled back global transaction: {}", xid, t);
            } else {
                globalTransactionManager.commit(xid);
                log.info("Committed global transaction despite exception: {}", xid);
            }
            throw t;
        } finally {
            // 清理RPC调用标记
            RpcCallContext.clear();

            // 恢复之前的事务（如果有）
            if (propagation == com.dtc.annotations.transaction.DistributedTransactional.Propagation.REQUIRES_NEW && existingXid != null) {
                TransactionContext.setXID(existingXid);
            } else {
                TransactionContext.clear();
            }
        }
    }

    /**
     * ✅ 移除旧的checkIfHasRemoteCall方法，使用RpcCallContext替代
     */
    // private boolean checkIfHasRemoteCall() { ... } // 删除此方法
}
```

#### 步骤 4：在 RPC 服务端接收并传播 XID

```java
// 修改 net-cluster/cluster-rpc/src/main/java/com/dtc/net/cluster/rpc/RpcHandler.java

package com.dtc.net.cluster.rpc;

import com.dtc.core.persistence.transaction.distributed.TransactionContext;
// ... 其他imports

public class RpcHandler implements RequestHandler {
    // ... 现有代码 ...

    @Override
    public void handle(RpcRequest request, RpcResponse.Builder responseBuilder) {
        // ✅ 接收并设置分布式事务XID
        String xid = request.getAttachmentsMap().get("X-Transaction-XID");
        if (xid != null && !xid.isEmpty()) {
            TransactionContext.setXID(xid);
            log.debug("Received transaction XID: {} from RPC call", xid);
        }

        try {
            // 处理请求
            // ... 现有处理逻辑 ...
        } finally {
            // 清理事务上下文
            if (xid != null) {
                TransactionContext.clear();
            }
        }
    }
}
```

---

## 实施检查清单

### 1. 统一 IoC 容器

- [ ] 确认哪些模块使用自研容器
- [ ] 迁移到 Guice
- [ ] 删除未使用的容器代码
- [ ] 更新文档

### 2. Disruptor 背压处理

- [ ] 实现 tryNext()版本
- [ ] 添加拒绝策略配置
- [ ] 添加监控指标
- [ ] 编写单元测试
- [ ] 性能测试

### 3. 分布式事务 RPC 拦截

- [ ] 创建 RpcCallContext
- [ ] 修改 RPC 调用处理器
- [ ] 修改 SmartTransactionInterceptor
- [ ] 修改 RPC 服务端处理器
- [ ] 编写集成测试
- [ ] 验证事务传播

---

## 测试建议

### 单元测试

```java
// DisruptorQueue背压测试
@Test
public void testBackpressureWithRetry() {
    DisruptorQueue<String> queue = new DisruptorQueue<>(1024, 100, 3, RejectPolicy.RETRY);
    // 填满队列
    // 测试发布超时和重试
}

// RPC调用标记测试
@Test
public void testRpcCallMarking() {
    RpcCallContext.reset();
    assertFalse(RpcCallContext.hasRpcCall());

    RpcCallContext.markRpcCall();
    assertTrue(RpcCallContext.hasRpcCall());
    assertEquals(1, RpcCallContext.getRpcCallCount());
}
```

### 集成测试

```java
// 分布式事务+RPC集成测试
@Test
public void testDistributedTransactionWithRpc() {
    // 1. 开启分布式事务
    // 2. 执行RPC调用
    // 3. 验证事务正确提交
}
```

---

## 回滚计划

如果修复出现问题，可以：

1. 保留旧代码分支
2. 通过配置开关控制新旧实现
3. 逐步灰度发布

---

_文档版本：1.0_
_最后更新：2024 年_
