package com.eloader.core;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModDescriptor {
    private ModDescriptor() {}

    public static Map<String, String> parse(String text) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String raw : text.split("\r?\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue;
            if (line.startsWith("[") && line.endsWith("]")) continue;
            String norm = line.replace('＝', '=').replace('：', ':');
            int eq = norm.indexOf('=');
            if (eq < 0) eq = norm.indexOf(':');
            if (eq < 0) continue;
            String k = norm.substring(0, eq).trim();
            String v = norm.substring(eq + 1).trim();
            if (k.isEmpty()) continue;
            map.put(k, v);
        }
        return map;
    }

    public static String require(Map<String, String> cfg, String key) {
        String v = cfg.get(key);
        if (v == null || v.isEmpty()) throw new IllegalArgumentException("模组资料缺少字段: " + key);
        return v;
    }
}
