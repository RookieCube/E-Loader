package com.eloader.core;

import com.eloader.hook.ELoaderHookRuntime;
import com.eloader.hook.HookRegistry;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class KeyBindingRuntime {
    public record Binding(String modId, String name, int keyCode, String subroutine) {}

    private static final List<Binding> BINDINGS = new CopyOnWriteArrayList<>();
    private static volatile boolean hookInstalled = false;

    private KeyBindingRuntime() {}

    public static void register(String name, int keyCode, String subroutine) {
        String modId = ELoaderRuntime.currentModId();
        ELoaderRuntime.ModInstance m = ELoaderRuntime.mod(modId);
        try {
            Class.forName(m.className(), false, m.loader()).getDeclaredMethod(subroutine);
        } catch (Throwable t) {
            throw new IllegalArgumentException("本模组里没有叫这个名字的无参子程序: " + subroutine);
        }
        BINDINGS.removeIf(b -> b.modId().equals(modId) && b.name().equals(name));
        BINDINGS.add(new Binding(modId, name, keyCode, subroutine));
        if (!hookInstalled) {
            synchronized (KeyBindingRuntime.class) {
                if (!hookInstalled) {
                    HookRegistry.registerInternal("net.minecraft.client.KeyboardHandler", "keyPress", "head", KeyBindingRuntime::onKeyPress);
                    hookInstalled = true;
                }
            }
        }
        ELoaderRuntime.log("模组 " + modId + " 注册了按键绑定: " + name + " (键码 " + keyCode + ") -> " + subroutine);
    }

    public static void onKeyPress() {
        int code = ELoaderHookRuntime.currentKeyCode();
        int action = ELoaderHookRuntime.currentKeyAction();
        if (action != 1) return;
        for (Binding b : BINDINGS) {
            if (b.keyCode() != code) continue;
            ELoaderRuntime.ModInstance m = ELoaderRuntime.mod(b.modId());
            if (m == null) continue;
            try {
                Method meth = Class.forName(m.className(), false, m.loader()).getDeclaredMethod(b.subroutine());
                ELoaderRuntime.runWithContext(b.modId(), () -> {
                    try {
                        meth.invoke(null);
                    } catch (Throwable t) {
                        ELoaderRuntime.log("按键绑定回调炸了: " + b.modId() + "/" + b.subroutine() + " -> " + t);
                        t.printStackTrace(System.out);
                    }
                });
            } catch (Throwable t) {
                ELoaderRuntime.log("按键绑定回调失败: " + b.modId() + "/" + b.subroutine() + " -> " + t);
            }
        }
    }
}
