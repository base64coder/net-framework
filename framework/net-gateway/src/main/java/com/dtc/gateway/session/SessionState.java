package com.dtc.gateway.session;

/**
 * 玩家网关长连接会话生命周期状态机。
 */
public enum SessionState {
    /** TCP/WS 已建连，处于 5s 首包认证窗口内 */
    CONNECTED,
    /** 已通过 OIDC JWT 首包认证 */
    AUTHENTICATED,
    /** 已绑定有状态房间/战斗服节点（粘性路由态） */
    BOUND_ROOM,
    /** 网络闪断暂离态（保留 60s 环形下行滑窗缓存等待重连） */
    DETACHED,
    /** 会话彻底关闭并已回收槽位 */
    CLOSED
}
