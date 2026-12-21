package com.eloader.api;

import com.eloader.core.ELoaderRuntime;
import com.eloader.hook.ELoaderHookRuntime;
import com.eloader.hook.HookRegistry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ELoader {
    private ELoader() {}

    // ---------- 写 ----------

    public static void 输出日志(String 要说的内容) {
        System.out.println("[E-Loader/" + ELoaderRuntime.currentModId() + "] " + (要说的内容 == null ? "" : 要说的内容));
    }

    public static int 信息框(String 内容, int 图标, String 标题, int 返回按键) {
        String title = 标题 == null || 标题.isEmpty() ? "" : "[" + 标题 + "] ";
        System.out.println("[E-Loader/" + ELoaderRuntime.currentModId() + "] " + title + (内容 == null ? "" : 内容));
        return 0;
    }

    public static void 调试输出(Object 要输出的东西) {
        System.out.println("[E-Loader 调试输出] " + 要输出的东西);
    }

    // ---------- 置 ----------

    public static void 置钩子方法头(String 类的完整名字, String 方法的裸名字, String 子程序的名字) {
        挂(类的完整名字, 方法的裸名字, "head", 子程序的名字);
    }

    public static void 置钩子方法尾(String 类的完整名字, String 方法的裸名字, String 子程序的名字) {
        挂(类的完整名字, 方法的裸名字, "tail", 子程序的名字);
    }

    private static void 挂(String 类的完整名字, String 方法的裸名字, String 点子, String 子程序的名字) {
        String modId = ELoaderRuntime.currentModId();
        ELoaderRuntime.ModInstance m = ELoaderRuntime.mod(modId);
        try {
            Class.forName(m.className(), false, m.loader()).getDeclaredMethod(子程序的名字);
        } catch (Throwable t) {
            throw new IllegalArgumentException("本模组里没有叫这个名字的无参子程序: " + 子程序的名字);
        }
        HookRegistry.register(类的完整名字, 方法的裸名字, 点子, new HookRegistry.Callback(modId, m.className(), 子程序的名字));
        ELoaderRuntime.log("模组 " + modId + " 置了钩子: " + 类的完整名字 + "#" + 方法的裸名字 + " [" + 点子 + "] -> " + 子程序的名字);
    }

    public static String 置模组文本文件(String 文件名, String 内容) {
        try {
            Path dir = ELoaderRuntime.currentMod().dataDir();
            Path p = dir.resolve(文件名).normalize();
            if (!p.startsWith(dir)) throw new IllegalArgumentException("文件名不能跑到模组文件夹外面去: " + 文件名);
            if (p.getParent() != null) Files.createDirectories(p.getParent());
            Files.writeString(p, 内容 == null ? "" : 内容, StandardCharsets.UTF_8);
            return p.toString();
        } catch (IOException e) {
            throw new RuntimeException("写文件失败: " + e, e);
        }
    }

    // ---------- 取 ----------

    public static String 取模组编号() { return ELoaderRuntime.currentModId(); }
    public static String 取模组名字() { return ELoaderRuntime.currentMod().name(); }
    public static String 取模组版本() { return ELoaderRuntime.currentMod().version(); }

    public static boolean 取模组是否存在(String 模组编号) {
        return ELoaderRuntime.isLoaded(模组编号);
    }

    public static int 取已加载模组个数() {
        return ELoaderRuntime.loadedModCount();
    }
    public static String 取模组目录() { return ELoaderRuntime.currentMod().dataDir().toString(); }

    public static String 取模组文本文件(String 文件名) {
        try {
            Path dir = ELoaderRuntime.currentMod().dataDir();
            Path p = dir.resolve(文件名).normalize();
            if (!p.startsWith(dir)) throw new IllegalArgumentException("文件名不能跑到模组文件夹外面去: " + 文件名);
            if (!Files.exists(p)) return "";
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("读文件失败: " + e, e);
        }
    }

    public static int 取服务器游戏刻() {
        return ELoaderHookRuntime.currentTickCount();
    }

    public static boolean 取客户端是否运行() {
        return ELoaderHookRuntime.isClientRunning();
    }

    public static String 取服务器模组名() {
        return ELoaderHookRuntime.serverModName();
    }

    public static String 取服务器版本() {
        return ELoaderHookRuntime.serverVersion();
    }

    public static void 取消调用() {
        ELoaderHookRuntime.currentContext().cancelled = true;
    }

    public static void 取消调用并返回(Object 值) {
        ELoaderHookRuntime.HookContext ctx = ELoaderHookRuntime.currentContext();
        ctx.cancelled = true;
        ctx.returnValue = 值;
        ctx.returnValueSet = true;
    }

    public static boolean 取钩子是否已取消() {
        return ELoaderHookRuntime.currentContext().cancelled;
    }

    // ---------- 登记事件（ELoader 支持库，Fabric API 子集） ----------

    public static void 登记客户端刻事件(String 子程序名) {
        挂("net.minecraft.client.Minecraft", "tick", "head", 子程序名);
    }

    public static void 登记服务器刻事件(String 子程序名) {
        挂("net.minecraft.server.MinecraftServer", "tickServer", "head", 子程序名);
    }

    public static void 登记服务器停止事件(String 子程序名) {
        挂("net.minecraft.server.MinecraftServer", "stopServer", "tail", 子程序名);
    }

    public static void 登记客户端停止事件(String 子程序名) {
        挂("net.minecraft.client.Minecraft", "stop", "tail", 子程序名);
    }

    public static void 登记界面渲染事件(String 子程序名) {
        挂("net.minecraft.client.gui.screens.Screen", "extractRenderStateWithTooltipAndSubtitles", "tail", 子程序名);
    }

    public static void 登记按键事件(String 子程序名) {
        挂("net.minecraft.client.KeyboardHandler", "keyPress", "head", 子程序名);
    }

    public static void 登记界面打开事件(String 子程序名) {
        挂("net.minecraft.client.gui.screens.Screen", "init", "head", 子程序名);
    }

    public static void 登记鼠标事件(String 子程序名) {
        挂("net.minecraft.client.MouseHandler", "onButton", "head", 子程序名);
    }

    public static int 取当前鼠标按键() {
        return ELoaderHookRuntime.currentMouseButton();
    }

    public static int 取当前鼠标动作() {
        return ELoaderHookRuntime.currentMouseAction();
    }

    public static void 注册按键绑定(String 键名字, int 键码, String 子程序名) {
        com.eloader.core.KeyBindingRuntime.register(键名字, 键码, 子程序名);
    }

    public static void 置注册表项(String 类别, String 键, Object 值) {
        com.eloader.core.Registries.put(类别, 键, 值);
    }

    public static Object 取注册表项(String 类别, String 键) {
        return com.eloader.core.Registries.get(类别, 键);
    }

    public static int 取注册表项个数(String 类别) {
        return com.eloader.core.Registries.size(类别);
    }

    public static String 取注册表项键(String 类别, int 序号) {
        return com.eloader.core.Registries.keyAt(类别, 序号);
    }

    public static Object 调用无参方法(Object 对象, String 方法名) {
        if (对象 == null) throw new IllegalArgumentException("对象是空的，没法调用方法: " + 方法名);
        try {
            java.lang.reflect.Method m;
            try { m = 对象.getClass().getMethod(方法名); }
            catch (NoSuchMethodException e) { m = 对象.getClass().getDeclaredMethod(方法名); }
            m.setAccessible(true);
            return m.invoke(对象);
        } catch (Throwable t) {
            throw new RuntimeException("调用无参方法失败: " + 方法名 + " -> " + t, t);
        }
    }

    private static final Object INCOMPATIBLE = new Object();

    public static Object 调用方法(Object 对象, String 方法名, java.util.List<Object> 参数列表) {
        if (对象 == null) throw new IllegalArgumentException("对象是空的，没法调用方法: " + 方法名);
        Object[] args = 参数列表 == null ? new Object[0] : 参数列表.toArray();
        java.lang.reflect.Method target = null;
        Object[] converted = null;
        for (java.lang.reflect.Method m : 对象.getClass().getMethods()) {
            if (!m.getName().equals(方法名) || m.getParameterCount() != args.length) continue;
            Class<?>[] pt = m.getParameterTypes();
            Object[] conv = new Object[args.length];
            boolean ok = true;
            for (int i = 0; i < args.length; i++) {
                Object c = 转换参数(args[i], pt[i]);
                if (c == INCOMPATIBLE) { ok = false; break; }
                conv[i] = c;
            }
            if (ok) { target = m; converted = conv; break; }
        }
        if (target == null) throw new RuntimeException("找不到匹配的方法: " + 方法名 + "（参数个数 " + args.length + "）");
        try {
            target.setAccessible(true);
            return target.invoke(对象, converted);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new RuntimeException("调用方法 " + 方法名 + " 抛异常: " + e.getCause(), e.getCause());
        } catch (Throwable t) {
            throw new RuntimeException("调用方法失败: " + 方法名 + " -> " + t, t);
        }
    }

    private static Object 转换参数(Object arg, Class<?> want) {
        if (want == int.class) { if (arg instanceof Number n) return n.intValue(); return INCOMPATIBLE; }
        if (want == long.class) { if (arg instanceof Number n) return n.longValue(); return INCOMPATIBLE; }
        if (want == double.class) { if (arg instanceof Number n) return n.doubleValue(); return INCOMPATIBLE; }
        if (want == float.class) { if (arg instanceof Number n) return n.floatValue(); return INCOMPATIBLE; }
        if (want == short.class) { if (arg instanceof Number n) return n.shortValue(); return INCOMPATIBLE; }
        if (want == byte.class) { if (arg instanceof Number n) return n.byteValue(); return INCOMPATIBLE; }
        if (want == char.class) { if (arg instanceof Character c) return c; if (arg instanceof Number n) return (char) n.intValue(); return INCOMPATIBLE; }
        if (want == boolean.class) { if (arg instanceof Boolean b) return b; return INCOMPATIBLE; }
        if (arg == null) return null;
        if (want.isInstance(arg)) return arg;
        return INCOMPATIBLE;
    }

    public static Object 取字段(Object 对象, String 字段名) {
        if (对象 == null) throw new IllegalArgumentException("对象是空的，没法取字段: " + 字段名);
        for (Class<?> c = 对象.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(字段名);
                f.setAccessible(true);
                return f.get(对象);
            } catch (NoSuchFieldException e) {
                // 继续向上找
            } catch (Throwable t) {
                throw new RuntimeException("取字段失败: " + 字段名 + " -> " + t, t);
            }
        }
        throw new RuntimeException("找不到字段: " + 字段名);
    }

    public static void 置字段(Object 对象, String 字段名, Object 值) {
        if (对象 == null) throw new IllegalArgumentException("对象是空的，没法置字段: " + 字段名);
        for (Class<?> c = 对象.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(字段名);
                f.setAccessible(true);
                f.set(对象, 值);
                return;
            } catch (NoSuchFieldException e) {
                // 继续向上找
            } catch (Throwable t) {
                throw new RuntimeException("置字段失败: " + 字段名 + " -> " + t, t);
            }
        }
        throw new RuntimeException("找不到字段: " + 字段名);
    }

    public static int 取当前按键键码() {
        return ELoaderHookRuntime.currentKeyCode();
    }

    public static int 取当前按键动作() {
        return ELoaderHookRuntime.currentKeyAction();
    }

    public static void 登记字符输入事件(String 子程序名) {
        挂("net.minecraft.client.KeyboardHandler", "charTyped", "head", 子程序名);
    }

    public static int 取当前字符代码() {
        return ELoaderHookRuntime.currentCharCode();
    }

    public static String 取模组资源文本(String 路径) {
        try {
            ELoaderRuntime.ModInstance m = ELoaderRuntime.currentMod();
            String p = 路径.replace('\\', '/');
            while (p.startsWith("/")) p = p.substring(1);
            if (p.contains("..")) throw new IllegalArgumentException("资源路径不能包含 ..: " + 路径);
            try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(m.jar().toFile())) {
                java.util.zip.ZipEntry e = zf.getEntry(p);
                if (e == null) return "";
                return new String(zf.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new RuntimeException("读模组资源失败: " + e, e);
        }
    }

    // ---------- 钩子上下文里的取 / 置 ----------

    public static Object 取钩子宿主对象() {
        return ELoaderHookRuntime.currentContext().host;
    }

    public static int 取钩子参数个数() {
        return ELoaderHookRuntime.currentContext().args.length;
    }

    public static Object 取钩子参数(int 序号) {
        ELoaderHookRuntime.HookContext ctx = ELoaderHookRuntime.currentContext();
        if (序号 < 1 || 序号 > ctx.args.length) throw new IllegalArgumentException("错误(10009): 钩子参数下标超出范围: " + 序号);
        return ctx.args[序号 - 1];
    }

    public static void 置钩子参数(int 序号, Object 值) {
        ELoaderHookRuntime.HookContext ctx = ELoaderHookRuntime.currentContext();
        if (序号 < 1 || 序号 > ctx.args.length) throw new IllegalArgumentException("错误(10009): 钩子参数下标超出范围: " + 序号);
        ctx.args[序号 - 1] = 值;
    }

    public static Object 取钩子返回值() {
        return ELoaderHookRuntime.currentContext().returnValue;
    }

    public static void 置钩子返回值(Object 值) {
        ELoaderHookRuntime.HookContext ctx = ELoaderHookRuntime.currentContext();
        ctx.returnValue = 值;
        ctx.returnValueSet = true;
    }

    public static String 取钩子位置() {
        return ELoaderHookRuntime.currentContext().point;
    }

    // ---------- 停 ----------

    public static void 停服务器() {
        ELoaderHookRuntime.stopServer();
    }

    public static void 停客户端() {
        ELoaderHookRuntime.stopClient();
    }
}
