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

    public static void 把这段话打印到服务器控制台里面去(String 要说的内容) {
        System.out.println("[E-Loader/" + ELoaderRuntime.currentModId() + "] " + (要说的内容 == null ? "" : 要说的内容));
    }

    public static int 弹出一个信息框但是服务器没有窗口所以只能打印到控制台(String 要说的内容) {
        System.out.println("[E-Loader/" + ELoaderRuntime.currentModId() + "] " + (要说的内容 == null ? "" : 要说的内容));
        return 0;
    }

    public static void 调试输出(Object 要输出的东西) {
        System.out.println("[E-Loader 调试输出] " + 要输出的东西);
    }

    public static void 把一个子程序挂到这个类的这个方法的这个方法开头上面去(String 类的完整名字, String 方法的裸名字, String 子程序的名字) {
        挂(类的完整名字, 方法的裸名字, "head", 子程序的名字);
    }

    public static void 把一个子程序挂到这个类的这个方法的这个方法结尾上面去(String 类的完整名字, String 方法的裸名字, String 子程序的名字) {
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
        ELoaderRuntime.log("模组 " + modId + " 挂了钩子: " + 类的完整名字 + "#" + 方法的裸名字 + " [" + 点子 + "] -> " + 子程序的名字);
    }

    public static String 拿到当前正在加载的模组的唯一编号() { return ELoaderRuntime.currentModId(); }
    public static String 拿到当前正在加载的模组外面显示的名字() { return ELoaderRuntime.currentMod().name(); }
    public static String 拿到当前正在加载的模组的版本号() { return ELoaderRuntime.currentMod().version(); }
    public static String 拿到当前正在加载的模组的专用文件夹的绝对路径() { return ELoaderRuntime.currentMod().dataDir().toString(); }

    public static String 往当前模组的专用文件夹里面写一个文本文件(String 文件名, String 内容) {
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

    public static String 从当前模组的专用文件夹里面读一个文本文件(String 文件名) {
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

    public static int 拿到这个服务器现在已经过去了多少个游戏刻() {
        return ELoaderHookRuntime.currentTickCount();
    }

    public static void 让这个服务器马上停下来() {
        ELoaderHookRuntime.stopServer();
    }

    public static void 让这个客户端马上停下来别玩了() {
        ELoaderHookRuntime.stopClient();
    }

    public static boolean 拿到这个客户端现在是不是还在运行() {
        return ELoaderHookRuntime.isClientRunning();
    }
}
