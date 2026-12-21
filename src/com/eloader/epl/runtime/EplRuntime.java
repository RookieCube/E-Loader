package com.eloader.epl.runtime;

public final class EplRuntime {
    private EplRuntime() {}

    public static String 到文本(Object o) {
        if (o == null) return "";
        if (o instanceof Boolean b) return b ? "真" : "假";
        return String.valueOf(o);
    }

    public static int 到整数(Object o) {
        if (o instanceof Number n) return n.intValue();
        if (o instanceof Boolean b) return b ? 1 : 0;
        String s = String.valueOf(o).trim();
        try { return Integer.parseInt(s); } catch (Exception e) { /* 继续 */ }
        try { return (int) Double.parseDouble(s); } catch (Exception e) { return 0; }
    }

    public static long 到长整数(Object o) {
        if (o instanceof Number n) return n.longValue();
        if (o instanceof Boolean b) return b ? 1L : 0L;
        String s = String.valueOf(o).trim();
        try { return Long.parseLong(s); } catch (Exception e) { /* 继续 */ }
        try { return (long) Double.parseDouble(s); } catch (Exception e) { return 0L; }
    }

    public static double 到小数(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        if (o instanceof Boolean b) return b ? 1.0 : 0.0;
        try { return Double.parseDouble(String.valueOf(o).trim()); } catch (Exception e) { return 0.0; }
    }

    public static boolean 到逻辑(Object o) {
        if (o instanceof Boolean b) return b;
        if (o instanceof Number n) return n.doubleValue() != 0.0;
        String s = String.valueOf(o).trim();
        return s.equals("真") || s.equalsIgnoreCase("true") || s.equals("1");
    }

    public static String 拼(Object a, Object b) {
        return 到文本(a) + 到文本(b);
    }

    public static boolean 文本相等(Object a, Object b) {
        return 到文本(a).equals(到文本(b));
    }

    public static int 文本比较(Object a, Object b) {
        return 到文本(a).compareTo(到文本(b));
    }

    public static int 取文本长度(String s) {
        return s == null ? 0 : s.length();
    }

    public static String 取文本左边(String s, int n) {
        if (s == null) return "";
        if (n < 0) n = 0;
        if (n > s.length()) n = s.length();
        return s.substring(0, n);
    }

    public static String 取文本右边(String s, int n) {
        if (s == null) return "";
        if (n < 0) n = 0;
        if (n > s.length()) n = s.length();
        return s.substring(s.length() - n);
    }

    public static String 取文本中间(String s, int start, int len) {
        if (s == null) return "";
        if (start < 1) start = 1;
        if (len < 0) len = 0;
        int from = start - 1;
        if (from >= s.length()) return "";
        int to = Math.min(s.length(), from + len);
        return s.substring(from, to);
    }

    public static int 寻找文本(String s, String sub) {
        if (s == null || sub == null) return -1;
        int i = s.indexOf(sub);
        return i < 0 ? -1 : i + 1;
    }

    public static String 文本替换(String s, String from, String to) {
        if (s == null || from == null || to == null) return "";
        return s.replace(from, to);
    }

    public static int 求余数(int a, int b) {
        if (b == 0) return 0;
        return a % b;
    }

    public static void 延时(int ms) {
        try { Thread.sleep(Math.max(0, ms)); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    public static long 取现行时间戳() {
        return System.currentTimeMillis();
    }

    public static String 字符(int 代码) {
        return String.valueOf((char) 代码);
    }

    public static Object 取数组成员(java.util.List<Object> 数组, int 下标) {
        if (数组 == null) throw new RuntimeException("错误(10009): 数组还没有初始化。");
        if (下标 < 1 || 下标 > 数组.size()) throw new RuntimeException("错误(10009): 数组下标超出范围: " + 下标 + "（当前长度 " + 数组.size() + "）。");
        return 数组.get(下标 - 1);
    }

    public static void 置数组成员(java.util.List<Object> 数组, int 下标, Object 值) {
        if (数组 == null) throw new RuntimeException("错误(10009): 数组还没有初始化。");
        if (下标 < 1 || 下标 > 数组.size()) throw new RuntimeException("错误(10009): 数组下标超出范围: " + 下标 + "（当前长度 " + 数组.size() + "）。");
        数组.set(下标 - 1, 值);
    }
}
