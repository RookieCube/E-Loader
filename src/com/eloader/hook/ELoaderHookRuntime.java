package com.eloader.hook;

import com.eloader.core.ELoaderRuntime;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public final class ELoaderHookRuntime {
    private static volatile Object serverObject;
    private static final ConcurrentHashMap<String, Method> METHOD_CACHE = new ConcurrentHashMap<>();

    private ELoaderHookRuntime() {}

    public static void dispatch(String key) {
        dispatch(key, null);
    }

    public static void dispatch(String key, Object host) {
        if (host != null && isMinecraftServer(host)) serverObject = host;
        List<HookRegistry.Callback> list = HookRegistry.callbacks(key);
        if (list == null || list.isEmpty()) return;
        for (HookRegistry.Callback cb : list) {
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
    }

    private static boolean isMinecraftServer(Object o) {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("net.minecraft.server.MinecraftServer")) return true;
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
