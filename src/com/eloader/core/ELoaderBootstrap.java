package com.eloader.core;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public final class ELoaderBootstrap {
    private ELoaderBootstrap() {}

    public static void main(String[] args) throws Exception {
        Path runDir = Paths.get("").toAbsolutePath();
        String gameMain = "net.minecraft.server.Main";
        List<String> gameArgs = new ArrayList<>();
        boolean afterDash = false;
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (afterDash) { gameArgs.add(a); continue; }
            switch (a) {
                case "--": afterDash = true; break;
                case "--run-dir": runDir = Paths.get(args[++i]).toAbsolutePath().normalize(); break;
                case "--game-main": gameMain = args[++i]; break;
                default: throw new IllegalArgumentException("不认识的参数: " + a);
            }
        }
        if (gameArgs.isEmpty()) gameArgs.add("nogui");
        ELoaderRuntime.boot(runDir);
        ELoaderRuntime.log("把控制权交给游戏，主类: " + gameMain);
        Class<?> main = Class.forName(gameMain);
        main.getMethod("main", String[].class).invoke(null, (Object) gameArgs.toArray(new String[0]));
    }
}
