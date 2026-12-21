package com.eloader.core;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class ELoaderRuntime {
    public static final String SUPPORTED_GAME_VERSION = "26.2";

    public record ModInstance(String id, String name, String version, String entryName, String className,
                              Path jar, Path dataDir, URLClassLoader loader) {}

    private static final Map<String, ModInstance> MODS = new LinkedHashMap<>();
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();
    private static Path runDir;

    private ELoaderRuntime() {}

    private record PendingMod(Path jar, String fileName, String id, String name, String version, String entry, List<String> deps) {}

    public static void boot(Path runDirIn) {
        runDir = runDirIn.toAbsolutePath().normalize();
        Path modsDir = runDir.resolve("elmods");
        log("游戏版本 " + SUPPORTED_GAME_VERSION + "，模组文件夹: " + modsDir);
        if (!Files.isDirectory(modsDir)) {
            log("没有 elmods 文件夹，这次一个模组都不加载");
            return;
        }
        List<Path> jars;
        try (Stream<Path> st = Files.list(modsDir)) {
            jars = st.filter(p -> p.getFileName().toString().endsWith(".elmod")).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            log("列 elmods 文件夹失败: " + e);
            return;
        }
        List<PendingMod> pending = new ArrayList<>();
        java.util.Set<String> seenIds = new java.util.HashSet<>();
        for (Path jar : jars) {
            PendingMod p = readPending(jar, seenIds);
            if (p != null) pending.add(p);
        }
        java.util.Map<String, PendingMod> byId = new java.util.LinkedHashMap<>();
        for (PendingMod p : pending) byId.put(p.id, p);
        java.util.Set<String> failed = new java.util.HashSet<>();
        for (PendingMod p : pending) {
            for (String d : p.deps) {
                if (!byId.containsKey(d)) {
                    log("跳过 " + p.fileName + ": 缺少依赖 " + d);
                    failed.add(p.id);
                    break;
                }
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (PendingMod p : pending) {
                if (failed.contains(p.id)) continue;
                for (String d : p.deps) {
                    if (failed.contains(d)) {
                        log("跳过 " + p.fileName + ": 依赖的模组未加载: " + d);
                        failed.add(p.id);
                        changed = true;
                        break;
                    }
                }
            }
        }
        List<PendingMod> active = new ArrayList<>();
        for (PendingMod p : pending) if (!failed.contains(p.id)) active.add(p);
        List<PendingMod> ordered = new ArrayList<>();
        java.util.Set<String> scheduled = new java.util.HashSet<>();
        boolean progress = true;
        while (progress && !active.isEmpty()) {
            progress = false;
            java.util.Iterator<PendingMod> it = active.iterator();
            while (it.hasNext()) {
                PendingMod p = it.next();
                boolean ready = true;
                for (String d : p.deps) if (!scheduled.contains(d)) { ready = false; break; }
                if (ready) { ordered.add(p); scheduled.add(p.id); it.remove(); progress = true; }
            }
        }
        for (PendingMod p : active) log("跳过 " + p.fileName + ": 循环依赖: " + p.deps);
        for (PendingMod p : ordered) loadOne(p);
        log("模组加载阶段结束，成功 " + MODS.size() + " 个");
    }

    private static PendingMod readPending(Path jar, java.util.Set<String> seenIds) {
        String fileName = jar.getFileName().toString();
        try (ZipFile zf = new ZipFile(jar.toFile())) {
            ZipEntry de = zf.getEntry("META-INF/eloader.ini");
            if (de == null) { log("跳过 " + fileName + ": 缺少 META-INF/eloader.ini"); return null; }
            String text = new String(zf.getInputStream(de).readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> cfg = ModDescriptor.parse(text);
            String id, name, version, entry, need;
            try {
                id = ModDescriptor.require(cfg, "模组编号");
                name = ModDescriptor.require(cfg, "模组名字");
                version = ModDescriptor.require(cfg, "模组版本");
                entry = ModDescriptor.require(cfg, "启动入口子程序");
                need = ModDescriptor.require(cfg, "需要的游戏版本");
            } catch (IllegalArgumentException e) {
                log("跳过 " + fileName + ": " + e.getMessage());
                return null;
            }
            if (!ModNaming.isValidId(id)) { log("跳过 " + fileName + ": 模组编号不合法: " + id); return null; }
            if (!seenIds.add(id)) { log("跳过 " + fileName + ": 模组编号重复: " + id); return null; }
            if (!versionMatches(need)) {
                log("跳过 " + fileName + ": 需要的游戏版本是 " + need + "，当前是 " + SUPPORTED_GAME_VERSION);
                return null;
            }
            List<String> deps = new ArrayList<>();
            String depRaw = cfg.get("依赖的模组编号");
            if (depRaw != null) {
                for (String part : depRaw.split("[,，]")) {
                    String d = part.trim();
                    if (!d.isEmpty()) deps.add(d);
                }
            }
            return new PendingMod(jar, fileName, id, name, version, entry, deps);
        } catch (Throwable t) {
            log("读取 " + fileName + " 失败: " + t);
            return null;
        }
    }

    private static void loadOne(PendingMod p) {
        String fileName = p.fileName;
        try {
            String className = ModNaming.mainClass(p.id);
            URLClassLoader loader = new URLClassLoader(new URL[]{p.jar.toUri().toURL()}, ELoaderRuntime.class.getClassLoader());
            Class<?> cls;
            try {
                cls = Class.forName(className, true, loader);
            } catch (ClassNotFoundException e) {
                log("跳过 " + fileName + ": 找不到主类 " + className);
                return;
            }
            Method entryMethod;
            try {
                entryMethod = cls.getDeclaredMethod(p.entry);
            } catch (NoSuchMethodException e) {
                log("跳过 " + fileName + ": 主类里找不到入口子程序 " + p.entry);
                return;
            }
            if (!Modifier.isStatic(entryMethod.getModifiers())) {
                log("跳过 " + fileName + ": 入口子程序不是静态的（这是编译器的问题）");
                return;
            }
            Path dataDir = runDir.resolve("elmods-data").resolve(ModNaming.sanitizeId(p.id));
            Files.createDirectories(dataDir);
            ModInstance inst = new ModInstance(p.id, p.name, p.version, p.entry, className, p.jar, dataDir, loader);
            MODS.put(p.id, inst);
            runWithContext(p.id, () -> {
                log("正在启动模组 " + p.id + " (" + p.name + " " + p.version + ")");
                try {
                    entryMethod.invoke(null);
                } catch (InvocationTargetException e) {
                    log("模组 " + p.id + " 的入口子程序炸了: " + e.getCause());
                    if (e.getCause() != null) e.getCause().printStackTrace(System.out);
                } catch (Throwable t) {
                    log("调用模组 " + p.id + " 的入口子程序失败: " + t);
                    t.printStackTrace(System.out);
                }
            });
        } catch (Throwable t) {
            log("加载 " + fileName + " 失败: " + t);
            t.printStackTrace(System.out);
        }
    }

    public static boolean isLoaded(String modId) {
        return MODS.containsKey(modId);
    }

    public static int loadedModCount() {
        return MODS.size();
    }

    private static boolean versionMatches(String need) {
        for (String part : need.split("[,，]")) {
            String p = part.trim();
            if (p.equals("任意") || p.equals("*") || p.equals(SUPPORTED_GAME_VERSION)) return true;
        }
        return false;
    }

    public static ModInstance mod(String id) { return MODS.get(id); }

    public static ModInstance currentMod() {
        ModInstance m = MODS.get(currentModId());
        if (m == null) throw new IllegalStateException("当前模组没有注册: " + currentModId());
        return m;
    }

    public static String currentModId() {
        String id = CURRENT.get();
        if (id == null) throw new IllegalStateException("当前不在任何模组的上下文里");
        return id;
    }

    public static void runWithContext(String modId, Runnable r) {
        String prev = CURRENT.get();
        CURRENT.set(modId);
        try {
            r.run();
        } finally {
            if (prev == null) CURRENT.remove(); else CURRENT.set(prev);
        }
    }

    public static ClassLoader classLoaderOf(String modId) {
        ModInstance m = MODS.get(modId);
        return m == null ? null : m.loader();
    }

    public static Path runDir() { return runDir; }

    public static void log(String s) {
        System.out.println("[E-Loader] " + s);
    }
}
