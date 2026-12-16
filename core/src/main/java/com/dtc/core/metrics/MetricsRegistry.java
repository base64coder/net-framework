package com.dtc.core.metrics;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.DoubleSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.core.instrument.composite.CompositeMeterRegistry;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.util.internal.PlatformDependent;
import jakarta.inject.Singleton;

/**
 * 核心指标注册表（基于 Micrometer {@link MeterRegistry} 与 Prometheus / OpenMetrics 导出）。
 * <p>默认内置绑定：
 * <ul>
 *   <li>JVM 内存、线程与 CPU 指标；</li>
 *   <li>Netty 堆外内存 {@code netty.direct.memory.used.bytes} / {@code netty.direct.memory.max.bytes}；</li>
 *   <li>请求耗时 {@link Timer}（P50 / P95 / P99 分位数）；</li>
 *   <li>100% 兼容原有 {@code getCounter} / {@code incrementCounter} / {@code setGauge} / {@code reset} 接口。</li>
 * </ul>
 */
@Singleton
public class MetricsRegistry {

    private static final Logger log = LoggerFactory.getLogger(MetricsRegistry.class);

    private final @NotNull Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final @NotNull Map<String, AtomicLong> gauges = new ConcurrentHashMap<>();

    private volatile @NotNull CompositeMeterRegistry compositeRegistry;
    private volatile @NotNull SimpleMeterRegistry simpleRegistry;
    private volatile @Nullable MeterRegistry prometheusRegistry;
    private volatile @Nullable Method prometheusScrapeMethod;

    public MetricsRegistry() {
        rebuildMeterRegistries();
    }

    private synchronized void rebuildMeterRegistries() {
        CompositeMeterRegistry composite = new CompositeMeterRegistry();
        SimpleMeterRegistry simple = new SimpleMeterRegistry();
        composite.add(simple);

        MeterRegistry prom = tryCreatePrometheusRegistry();
        if (prom != null) {
            composite.add(prom);
        }

        this.simpleRegistry = simple;
        this.prometheusRegistry = prom;
        this.compositeRegistry = composite;

        bindBuiltinRuntimeMeters(composite);
    }

    @Nullable
    private MeterRegistry tryCreatePrometheusRegistry() {
        // 兼容 Micrometer 1.13+ (io.micrometer.prometheusmetrics.*) 与 1.12 (io.micrometer.prometheus.*)
        String[][] candidates = {
                { "io.micrometer.prometheusmetrics.PrometheusMeterRegistry",
                        "io.micrometer.prometheusmetrics.PrometheusConfig" },
                { "io.micrometer.prometheus.PrometheusMeterRegistry",
                        "io.micrometer.prometheus.PrometheusConfig" }
        };
        for (String[] pair : candidates) {
            try {
                Class<?> regClass = Class.forName(pair[0]);
                Class<?> cfgClass = Class.forName(pair[1]);
                Field defaultField = cfgClass.getField("DEFAULT");
                Object defaultCfg = defaultField.get(null);
                Constructor<?> ctor = regClass.getConstructor(cfgClass);
                MeterRegistry instance = (MeterRegistry) ctor.newInstance(defaultCfg);
                this.prometheusScrapeMethod = regClass.getMethod("scrape");
                log.debug("Attached native PrometheusMeterRegistry: {}", pair[0]);
                return instance;
            } catch (Throwable ignored) {
                // fallback to next candidate or built-in OpenMetrics formatter
            }
        }
        this.prometheusScrapeMethod = null;
        return null;
    }

    private void bindBuiltinRuntimeMeters(@NotNull MeterRegistry registry) {
        try {
            new JvmMemoryMetrics().bindTo(registry);
            new JvmThreadMetrics().bindTo(registry);
            new ProcessorMetrics().bindTo(registry);
        } catch (Exception e) {
            log.debug("Optional JVM metrics binder skipped", e);
        }

        Gauge.builder("netty.direct.memory.used.bytes", PlatformDependent::usedDirectMemory)
                .description("Netty off-heap direct memory used in bytes")
                .baseUnit("bytes")
                .register(registry);

        Gauge.builder("netty.direct.memory.max.bytes", PlatformDependent::maxDirectMemory)
                .description("Netty off-heap direct memory limit in bytes")
                .baseUnit("bytes")
                .register(registry);
    }

    /**
     * 获取底层 Micrometer {@link MeterRegistry}。
     */
    @NotNull
    public MeterRegistry getMeterRegistry() {
        return compositeRegistry;
    }

    /**
     * 获取计数器指标（同时桥接注册至 Micrometer）。
     */
    @NotNull
    public AtomicLong getCounter(@NotNull String name) {
        return counters.computeIfAbsent(name, k -> {
            AtomicLong holder = new AtomicLong(0);
            Gauge.builder(k, holder, AtomicLong::doubleValue)
                    .description("Application counter value: " + k)
                    .register(compositeRegistry);
            return holder;
        });
    }

    /**
     * 调整计数器指标（正数同时累加 Micrometer 单调 {@link Counter}，负数兼容存量增减语义）。
     */
    public void incrementCounter(@NotNull String name, long delta) {
        getCounter(name).addAndGet(delta);
        if (delta > 0) {
            Counter.builder(name + ".total")
                    .description("Monotonic counter total for " + name)
                    .register(compositeRegistry)
                    .increment(delta);
        }
    }

    /**
     * 设置仪表值（同步桥接至 Micrometer {@link Gauge}）。
     */
    public void setGauge(@NotNull String name, long value) {
        AtomicLong holder = gauges.computeIfAbsent(name, k -> {
            AtomicLong atomic = new AtomicLong(value);
            Gauge.builder(k, atomic, AtomicLong::doubleValue)
                    .description("Application gauge: " + k)
                    .register(compositeRegistry);
            return atomic;
        });
        holder.set(value);
    }

    /**
     * 注册动态实时拉取型 {@link Gauge}（如活跃连接数、分片队列使用率）。
     */
    public void registerDynamicGauge(
            @NotNull String name,
            @NotNull DoubleSupplier supplier,
            @NotNull String... tags) {
        Gauge.builder(name, supplier, DoubleSupplier::getAsDouble)
                .tags(tags)
                .register(compositeRegistry);
    }

    /**
     * 记录请求耗时（支持 P50 / P95 / P99 分位统计）。
     */
    public void recordTimer(@NotNull String name, long durationNanos, @NotNull String... tags) {
        if (durationNanos < 0) {
            return;
        }
        Timer.builder(name)
                .publishPercentiles(0.5, 0.95, 0.99)
                .tags(tags)
                .register(compositeRegistry)
                .record(durationNanos, TimeUnit.NANOSECONDS);
    }

    /**
     * 记录请求耗时（毫秒）。
     */
    public void recordTimerMs(@NotNull String name, long durationMs, @NotNull String... tags) {
        recordTimer(name, TimeUnit.MILLISECONDS.toNanos(Math.max(0L, durationMs)), tags);
    }

    /**
     * 获取仪表值。
     */
    public long getGauge(@NotNull String name) {
        AtomicLong holder = gauges.get(name);
        return holder != null ? holder.get() : 0L;
    }

    /**
     * 获取所有计数器指标快照。
     */
    @NotNull
    public Map<String, Long> getAllCounters() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        counters.forEach((name, counter) -> result.put(name, counter.get()));
        return result;
    }

    /**
     * 获取所有仪表指标快照。
     */
    @NotNull
    public Map<String, Long> getAllGauges() {
        Map<String, Long> snapshot = new ConcurrentHashMap<>();
        gauges.forEach((name, holder) -> snapshot.put(name, holder.get()));
        return Map.copyOf(snapshot);
    }

    /**
     * 导出标准 Prometheus / OpenMetrics 文本格式指标（用于 {@code /metrics} 采集端点）。
     */
    @NotNull
    public String scrapePrometheus() {
        MeterRegistry prom = this.prometheusRegistry;
        Method scrape = this.prometheusScrapeMethod;
        if (prom != null && scrape != null) {
            try {
                Object out = scrape.invoke(prom);
                if (out instanceof String text && !text.isBlank()) {
                    return text;
                }
            } catch (Exception e) {
                log.debug("Native Prometheus scrape failed, falling back to built-in exporter", e);
            }
        }
        return formatOpenMetrics(simpleRegistry);
    }

    @NotNull
    private static String formatOpenMetrics(@NotNull MeterRegistry registry) {
        StringBuilder sb = new StringBuilder(2048);
        for (Meter meter : registry.getMeters()) {
            Meter.Id id = meter.getId();
            String promName = sanitizePrometheusName(id.getName());
            String baseTags = formatTags(id.getTags(), null, null);

            if (meter instanceof Counter counter) {
                String counterName = promName.endsWith("_total") ? promName : promName + "_total";
                sb.append("# TYPE ").append(counterName).append(" counter\n");
                sb.append(counterName).append(baseTags).append(' ')
                        .append(formatDouble(counter.count())).append('\n');
            } else if (meter instanceof Gauge gauge) {
                double val = gauge.value();
                if (!Double.isNaN(val)) {
                    sb.append("# TYPE ").append(promName).append(" gauge\n");
                    sb.append(promName).append(baseTags).append(' ')
                            .append(formatDouble(val)).append('\n');
                }
            } else if (meter instanceof Timer timer) {
                String secName = promName + "_seconds";
                sb.append("# TYPE ").append(secName).append(" summary\n");
                HistogramSnapshot snap = timer.takeSnapshot();
                for (ValueAtPercentile p : snap.percentileValues()) {
                    String qTags = formatTags(id.getTags(), "quantile", formatDouble(p.percentile()));
                    sb.append(secName).append(qTags).append(' ')
                            .append(formatDouble(p.value(TimeUnit.SECONDS))).append('\n');
                }
                sb.append(secName).append("_count").append(baseTags).append(' ')
                        .append(timer.count()).append('\n');
                sb.append(secName).append("_sum").append(baseTags).append(' ')
                        .append(formatDouble(timer.totalTime(TimeUnit.SECONDS))).append('\n');
            }
        }
        return sb.toString();
    }

    @NotNull
    private static String sanitizePrometheusName(@NotNull String name) {
        String replaced = name.replaceAll("[^a-zA-Z0-9_:]", "_");
        if (replaced.isEmpty()) {
            return "dtc_metric";
        }
        char first = replaced.charAt(0);
        if (first >= '0' && first <= '9') {
            return "m_" + replaced;
        }
        return replaced;
    }

    @NotNull
    private static String formatTags(
            @NotNull Iterable<Tag> tags,
            @Nullable String extraKey,
            @Nullable String extraVal) {
        StringBuilder sb = new StringBuilder();
        for (Tag tag : tags) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(sanitizePrometheusName(tag.getKey()))
                    .append("=\"")
                    .append(escapeLabelValue(tag.getValue()))
                    .append('"');
        }
        if (extraKey != null && extraVal != null) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(extraKey).append("=\"").append(escapeLabelValue(extraVal)).append('"');
        }
        return sb.length() == 0 ? "" : "{" + sb + "}";
    }

    @NotNull
    private static String escapeLabelValue(@NotNull String v) {
        return v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    @NotNull
    private static String formatDouble(double value) {
        if (Double.isInfinite(value) || Double.isNaN(value)) {
            return "0.0";
        }
        return String.format(Locale.ROOT, "%.6f", value);
    }

    /**
     * 重置所有指标并重建注册表。
     */
    public synchronized void reset() {
        counters.clear();
        gauges.clear();
        try {
            compositeRegistry.close();
        } catch (Exception ignored) {
        }
        rebuildMeterRegistries();
        log.info("Metrics registry reset");
    }
}
