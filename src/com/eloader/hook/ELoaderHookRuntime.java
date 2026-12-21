package com.eloader.hook;

import com.eloader.core.ELoaderRuntime;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public final class ELoaderHookRuntime {
    private static volatile Object serverObject;
    private static volatile Object clientObject;
    private static final ConcurrentHashMap<String, Method> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final ThreadLocal<HookContext> CURRENT = new ThreadLocal<>();

    private ELoaderHookRuntime() {}

    public static final class HookContext {
        public final Object host;
        public final Object[] args;
        public final String point;
        public final Object defaultValue;
        public Object returnValue;
        public boolean returnValueSet;
        public boolean cancelled;

        HookContext(Object host, Object[] args, String point, Object returnValue, Object defaultValue) {
            this.host = host;
            this.args = args;
            this.point = point;
            this.returnValue = returnValue;
            this.defaultValue = defaultValue;
        }
    }

    public static final class HeadResult {
        public final Object value;
        HeadResult(Object value) { this.value = value; }
    }

    public static HookContext currentContext() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) throw new IllegalStateException("当前不在任何钩子回调的上下文里");
        return ctx;
    }

    public static HeadResult dispatchHead(String key, Object host, Object[] args, Object defaultValue) {
        HookContext ctx = run(key, host, args, "head", defaultValue, defaultValue);
        if (ctx == null || !ctx.cancelled) return null;
        return new HeadResult(ctx.returnValueSet ? ctx.returnValue : defaultValue);
    }

    public static Object headResultValue(HeadResult r) {
        return r == null ? null : r.value;
    }

    public static Object dispatchTail(String key, Object host, Object[] args, Object returnValue) {
        HookContext ctx = run(key, host, args, "tail", returnValue, null);
        if (ctx == null) return returnValue;
        return ctx.returnValueSet ? ctx.returnValue : returnValue;
    }

    private static HookContext run(String key, Object host, Object[] args, String point, Object returnValue, Object defaultValue) {
        if (host != null) {
            if (isInstanceOfNamed(host, "net.minecraft.server.MinecraftServer")) serverObject = host;
            else if (isInstanceOfNamed(host, "net.minecraft.client.Minecraft")) clientObject = host;
            else if (clientObject == null) captureClientFromHost(host);
        }
        List<HookRegistry.Callback> list = HookRegistry.callbacks(key);
        List<Runnable> internals = HookRegistry.internalActions(key);
        HookContext ctx = new HookContext(host, args == null ? new Object[0] : args, point, returnValue, defaultValue);
        if ((list == null || list.isEmpty()) && (internals == null || internals.isEmpty())) return ctx;
        HookContext prev = CURRENT.get();
        CURRENT.set(ctx);
        try {
            if (list != null) for (HookRegistry.Callback cb : list) {
                if ("__internal__".equals(cb.modId())) continue;
                try {
                    String cacheKey = cb.modId() + "#" + cb.subroutineName();
                    Method m = METHOD_CACHE.get(cacheKey);
                    if (m == null) {
                        ClassLoader cl = ELoaderRuntime.classLoaderOf(cb.modId());
                        Class<?> cls = Class.forName(cb.modClassName(), false, cl);
                        m = cls.getDeclaredMethod(cb.subroutineName());
                        m.setAccessible(true);
                        METHOD_CACHE.put(cacheKey, m);
                    }
                    final Method fm = m;
                    ELoaderRuntime.runWithContext(cb.modId(), () -> {
                        try {
                            fm.invoke(null);
                        } catch (Throwable t) {
                            ELoaderRuntime.log("钩子回调炸了: " + cb.modId() + "/" + cb.subroutineName() + " -> " + t);
                            t.printStackTrace(System.out);
                        }
                    });
                } catch (Throwable t) {
                    ELoaderRuntime.log("调用钩子回调失败: " + cb.modId() + "/" + cb.subroutineName() + " -> " + t);
                }
            }
            if (internals != null) {
                for (Runnable r : internals) {
                    try {
                        r.run();
                    } catch (Throwable t) {
                        ELoaderRuntime.log("内部钩子动作炸了: " + key + " -> " + t);
                        t.printStackTrace(System.out);
                    }
                }
            }
        } finally {
            if (prev == null) CURRENT.remove(); else CURRENT.set(prev);
        }
        return ctx;
    }

    public static int currentCharCode() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) return -1;
        for (Object a : ctx.args) {
            if (a != null && a.getClass().getName().equals("net.minecraft.client.input.CharacterEvent")) {
                try {
                    Object c = a.getClass().getMethod("codepoint").invoke(a);
                    if (c instanceof Number n) return n.intValue();
                } catch (Throwable t) {
                    ELoaderRuntime.log("取字符代码失败: " + t);
                    return -1;
                }
            }
        }
        return -1;
    }

    public static int currentMouseButton() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) return -1;
        for (Object a : ctx.args) {
            if (a != null && a.getClass().getName().equals("net.minecraft.client.input.MouseButtonInfo")) {
                try {
                    Object b = a.getClass().getMethod("button").invoke(a);
                    if (b instanceof Number n) return n.intValue();
                } catch (Throwable t) {
                    ELoaderRuntime.log("取鼠标按键失败: " + t);
                    return -1;
                }
            }
        }
        return -1;
    }

    public static int currentMouseAction() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) return 0;
        for (int i = 0; i < ctx.args.length; i++) {
            Object a = ctx.args[i];
            if (a != null && a.getClass().getName().equals("net.minecraft.client.input.MouseButtonInfo")) {
                if (i + 1 < ctx.args.length && ctx.args[i + 1] instanceof Number n) return n.intValue();
                return 0;
            }
        }
        return 0;
    }

    private static void captureClientFromHost(Object host) {
        for (Class<?> c = host.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField("minecraft");
                if (f.getType().getName().equals("net.minecraft.client.Minecraft")) {
                    f.setAccessible(true);
                    Object v = f.get(host);
                    if (v != null) clientObject = v;
                    return;
                }
            } catch (NoSuchFieldException e) {
                // 继续往上找
            } catch (Throwable t) {
                return;
            }
        }
    }

    private static boolean isInstanceOfNamed(Object o, String className) {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(className)) return true;
        }
        return false;
    }

    public static int currentTickCount() {
        Object s = serverObject;
        if (s == null) return -1;
        try {
            return (Integer) s.getClass().getMethod("getTickCount").invoke(s);
        } catch (Throwable t) {
            ELoaderRuntime.log("拿游戏刻数失败: " + t);
            return -1;
        }
    }

    public static String serverModName() {
        return serverString("getServerModName");
    }

    public static String serverVersion() {
        return serverString("getServerVersion");
    }

    public static int currentKeyCode() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) return -1;
        for (Object a : ctx.args) {
            if (a != null && a.getClass().getName().equals("net.minecraft.client.input.KeyEvent")) {
                try {
                    Object k = a.getClass().getMethod("key").invoke(a);
                    if (k instanceof Number n) return n.intValue();
                } catch (Throwable t) {
                    ELoaderRuntime.log("取按键键码失败: " + t);
                    return -1;
                }
            }
        }
        return -1;
    }

    public static int currentKeyAction() {
        HookContext ctx = CURRENT.get();
        if (ctx == null) return 0;
        for (int i = 0; i < ctx.args.length; i++) {
            Object a = ctx.args[i];
            if (a != null && a.getClass().getName().equals("net.minecraft.client.input.KeyEvent")) {
                if (i > 0 && ctx.args[i - 1] instanceof Number n) return n.intValue();
                return 0;
            }
        }
        return 0;
    }

    private static String serverString(String methodName) {
        Object s = serverObject;
        if (s == null) return "";
        try {
            Object v = s.getClass().getMethod(methodName).invoke(s);
            return String.valueOf(v);
        } catch (Throwable t) {
            ELoaderRuntime.log("调用服务器方法 " + methodName + " 失败: " + t);
            return "";
        }
    }

    public static void stopClient() {
        Object c = clientObject;
        if (c == null) { ELoaderRuntime.log("还不知道客户端是哪个，停不了"); return; }
        try {
            c.getClass().getMethod("stop").invoke(c);
        } catch (Throwable t) {
            ELoaderRuntime.log("停客户端失败: " + t);
        }
    }

    public static boolean isClientRunning() {
        Object c = clientObject;
        if (c == null) return false;
        try {
            return (Boolean) c.getClass().getMethod("isRunning").invoke(c);
        } catch (Throwable t) {
            ELoaderRuntime.log("查客户端状态失败: " + t);
            return false;
        }
    }

    public static void stopServer() {
        Object s = serverObject;
        if (s == null) { ELoaderRuntime.log("还不知道服务器是哪个，停不了"); return; }
        try {
            s.getClass().getMethod("halt", boolean.class).invoke(s, false);
        } catch (Throwable t) {
            ELoaderRuntime.log("停服务器失败: " + t);
        }
    }
}
