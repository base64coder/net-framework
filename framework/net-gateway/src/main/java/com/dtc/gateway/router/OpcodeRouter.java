package com.dtc.gateway.router;

import com.dtc.annotations.protocol.GameCmd;
import com.dtc.annotations.protocol.GameHandler;
import com.dtc.gateway.protocol.GamePacket;
import com.dtc.gateway.session.GameSession;
import io.netty.channel.ChannelHandlerContext;
import jakarta.inject.Singleton;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Objects;

/**
 * 基于二维分段紧凑数组的 {@code O(1)} 零装箱 Opcode 路由器。
 * <ul>
 *   <li>{@code int opcode = ((moduleId & 0xFFFF) << 16) | (cmdId & 0xFFFF)}；</li>
 *   <li>内置支持 {@code Module=1} 网关控制指令（{@code Cmd=1} 首包认证/重连、{@code Cmd=2} 续期/切租户、{@code Cmd=3} 续期提醒、{@code Cmd=4} 心跳）；</li>
 *   <li>支持扫描 {@link GameHandler} / {@link GameCmd} 注解并预绑定 {@link MethodHandle}；未命中本地路由的模块自动交由集群后端代理转发。</li>
 * </ul>
 */
@Singleton
public class OpcodeRouter {

    public static final int MODULE_SYSTEM = 1;
    public static final int CMD_AUTH_OR_RECONNECT = 1;
    public static final int CMD_RENEW_OR_SWITCH_TENANT = 2;
    public static final int CMD_TOKEN_EXPIRING_REMINDER = 3;
    public static final int CMD_HEARTBEAT = 4;
    public static final int CMD_SYSTEM_NOTICE = 5;

    public record RouteEntry(
            int opcode,
            int moduleId,
            int cmdId,
            boolean requireAuth,
            String description,
            GameCmdHandler handler) {
    }

    private volatile RouteEntry[][] moduleTable = new RouteEntry[32][];

    public static int toOpcode(int moduleId, int cmdId) {
        return ((moduleId & 0xFFFF) << 16) | (cmdId & 0xFFFF);
    }

    public static int extractModuleId(int opcode) {
        return (opcode >>> 16) & 0xFFFF;
    }

    public static int extractCmdId(int opcode) {
        return opcode & 0xFFFF;
    }

    /**
     * 热路径 {@code O(1)} 纯数组下标寻址（零锁、零哈希、零对象装箱）。
     */
    public RouteEntry lookup(int moduleId, int cmdId) {
        int m = moduleId & 0xFFFF;
        RouteEntry[][] mods = this.moduleTable;
        if (m >= mods.length) {
            return null;
        }
        RouteEntry[] cmds = mods[m];
        int c = cmdId & 0xFFFF;
        if (cmds == null || c >= cmds.length) {
            return null;
        }
        return cmds[c];
    }

    public RouteEntry lookup(int opcode) {
        return lookup(extractModuleId(opcode), extractCmdId(opcode));
    }

    public synchronized void register(
            int moduleId,
            int cmdId,
            boolean requireAuth,
            String description,
            GameCmdHandler handler) {
        Objects.requireNonNull(handler, "handler");
        if (moduleId < 0 || moduleId > 0xFFFF || cmdId < 0 || cmdId > 0xFFFF) {
            throw new IllegalArgumentException("moduleId/cmdId out of uint16 range: " + moduleId + ":" + cmdId);
        }

        RouteEntry[][] newMods = this.moduleTable;
        if (moduleId >= newMods.length) {
            int nextLen = Math.min(65536, Math.max(moduleId + 1, newMods.length * 2));
            newMods = Arrays.copyOf(newMods, nextLen);
        } else {
            newMods = newMods.clone();
        }

        RouteEntry[] cmds = newMods[moduleId];
        if (cmds == null) {
            cmds = new RouteEntry[Math.max(16, cmdId + 1)];
        } else if (cmdId >= cmds.length) {
            int nextCmdLen = Math.min(65536, Math.max(cmdId + 1, cmds.length * 2));
            cmds = Arrays.copyOf(cmds, nextCmdLen);
        } else {
            cmds = cmds.clone();
        }

        cmds[cmdId] = new RouteEntry(
                toOpcode(moduleId, cmdId),
                moduleId,
                cmdId,
                requireAuth,
                description == null ? "" : description,
                handler);
        newMods[moduleId] = cmds;
        this.moduleTable = newMods;
    }

    /**
     * 扫描标注了 {@link GameHandler} 或包含 {@link GameCmd} 方法的本地处理器实例并注册路由。
     */
    public int registerAnnotatedBean(Object bean) {
        if (bean == null) {
            return 0;
        }
        Class<?> clazz = bean.getClass();
        boolean classAnnotated = clazz.isAnnotationPresent(GameHandler.class);
        int registered = 0;
        for (Method method : clazz.getDeclaredMethods()) {
            GameCmd cmdAnn = method.getAnnotation(GameCmd.class);
            if (cmdAnn == null) {
                continue;
            }
            method.setAccessible(true);
            GameCmdHandler boundHandler = bindMethodHandle(bean, method);
            register(cmdAnn.module(), cmdAnn.cmd(), cmdAnn.requireAuth(), cmdAnn.description(), boundHandler);
            registered++;
        }
        if (registered == 0 && classAnnotated) {
            for (Method method : clazz.getMethods()) {
                GameCmd cmdAnn = method.getAnnotation(GameCmd.class);
                if (cmdAnn != null) {
                    GameCmdHandler boundHandler = bindMethodHandle(bean, method);
                    register(cmdAnn.module(), cmdAnn.cmd(), cmdAnn.requireAuth(), cmdAnn.description(), boundHandler);
                    registered++;
                }
            }
        }
        return registered;
    }

    private static GameCmdHandler bindMethodHandle(Object target, Method method) {
        try {
            method.setAccessible(true);
            MethodHandle mh = MethodHandles.lookup().unreflect(method).bindTo(target);
            Class<?>[] params = method.getParameterTypes();
            return (ctx, session, packet) -> {
                Object result;
                try {
                    if (params.length == 0) {
                        result = mh.invoke();
                    } else if (params.length == 1 && params[0] == GamePacket.class) {
                        result = mh.invoke(packet);
                    } else if (params.length == 1 && params[0] == byte[].class) {
                        result = mh.invoke(packet.payload());
                    } else if (params.length == 2
                            && params[0] == GameSession.class
                            && params[1] == GamePacket.class) {
                        result = mh.invoke(session, packet);
                    } else if (params.length == 3
                            && ChannelHandlerContext.class.isAssignableFrom(params[0])
                            && params[1] == GameSession.class
                            && params[2] == GamePacket.class) {
                        result = mh.invoke(ctx, session, packet);
                    } else {
                        throw new IllegalArgumentException("Unsupported @GameCmd signature: " + method);
                    }
                } catch (Throwable t) {
                    if (t instanceof Exception ex) {
                        throw ex;
                    }
                    throw new RuntimeException(t);
                }
                if (result == null) {
                    return null;
                }
                if (result instanceof GamePacket gp) {
                    return gp;
                }
                if (result instanceof byte[] bytes) {
                    return GamePacket.response(packet.moduleId(), packet.cmdId(), packet.seqId(), bytes);
                }
                throw new IllegalStateException("Unsupported @GameCmd return type: " + result.getClass());
            };
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot unreflect @GameCmd method: " + method, e);
        }
    }
}
