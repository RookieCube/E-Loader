package com.eloader.hook;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class HookRegistry {
    public record Callback(String modId, String modClassName, String subroutineName) {}

    public static final class MethodHooks {
        public final List<Callback> head = new CopyOnWriteArrayList<>();
        public final List<Callback> tail = new CopyOnWriteArrayList<>();
    }

    private static final Callback INTERNAL = new Callback("__internal__", "", "");
    private static final ConcurrentHashMap<String, ConcurrentHashMap<String, MethodHooks>> BY_CLASS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, List<Callback>> BY_KEY = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, List<Runnable>> INTERNAL_ACTIONS = new ConcurrentHashMap<>();

    public static void registerInternal(String className, String methodName, String point, Runnable action) {
        String cls = className.trim();
        String m = methodName.trim();
        MethodHooks mh = BY_CLASS.computeIfAbsent(cls, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(m, k -> new MethodHooks());
        List<Callback> list = point.equals("tail") ? mh.tail : mh.head;
        if (!list.contains(INTERNAL)) list.add(INTERNAL);
        INTERNAL_ACTIONS.computeIfAbsent(key(cls, m, point), k -> new CopyOnWriteArrayList<>()).add(action);
    }

    public static List<Runnable> internalActions(String key) {
        return INTERNAL_ACTIONS.get(key);
    }

    private HookRegistry() {}

    public static void register(String className, String methodName, String point, Callback cb) {
        String cls = className.trim();
        String m = methodName.trim();
        MethodHooks mh = BY_CLASS.computeIfAbsent(cls, k -> new ConcurrentHashMap<>())
                .computeIfAbsent(m, k -> new MethodHooks());
        if (point.equals("tail")) mh.tail.add(cb); else mh.head.add(cb);
        BY_KEY.computeIfAbsent(key(cls, m, point), k -> new CopyOnWriteArrayList<>()).add(cb);
    }

    public static Map<String, MethodHooks> forClass(String dotClassName) {
        return BY_CLASS.get(dotClassName);
    }

    public static List<Callback> callbacks(String key) {
        return BY_KEY.get(key);
    }

    public static String key(String className, String methodName, String point) {
        return className + "#" + methodName + "#" + point;
    }
}
