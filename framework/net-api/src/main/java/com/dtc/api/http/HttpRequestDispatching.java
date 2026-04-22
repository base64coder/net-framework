package com.dtc.api.http;

import com.dtc.api.annotations.NotNull;

/**
 * HTTP 请求在内核中的统一派发入口：默认仅走路由，可选实现可先做 Servlet/MVC 再回落到路由。
 * <p>
 * 典型绑定：{@code RequestEntity<String>} / {@code ResponseEntity<String>}（由 {@code core} 与
 * {@code net-http-mvc} 在组装期通过 Guice TypeLiteral 等完成具体化）。
 * </p>
 *
 * @param <RQ> 请求模型（由应用模块决定，避免 {@code net-api} 依赖 {@code core}）
 * @param <RS> 响应模型
 */
public interface HttpRequestDispatching<RQ, RS> {

    @NotNull
    RS dispatch(@NotNull RQ request);
}
