package com.eloader.core;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Registries {
    private static final Map<String, LinkedHashMap<String, Object>> TABLES = new LinkedHashMap<>();

    private Registries() {}

    public static void put(String 类别, String 键, Object 值) {
        synchronized (TABLES) {
            TABLES.computeIfAbsent(类别, k -> new LinkedHashMap<>()).put(键, 值);
        }
    }

    public static Object get(String 类别, String 键) {
        synchronized (TABLES) {
            LinkedHashMap<String, Object> t = TABLES.get(类别);
            return t == null ? null : t.get(键);
        }
    }

    public static int size(String 类别) {
        synchronized (TABLES) {
            LinkedHashMap<String, Object> t = TABLES.get(类别);
            return t == null ? 0 : t.size();
        }
    }

    public static String keyAt(String 类别, int 序号) {
        synchronized (TABLES) {
            LinkedHashMap<String, Object> t = TABLES.get(类别);
            if (t == null || 序号 < 1 || 序号 > t.size()) return "";
            int i = 1;
            for (String k : t.keySet()) {
                if (i == 序号) return k;
                i++;
            }
            return "";
        }
    }
}
