package com.eloader.epl;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class EplCompilerCli {
    private EplCompilerCli() {}

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("用法: elc <模组目录> [-o 输出.elmod] [--keep-java 目录] [--api-jar eloader.jar]");
            System.exit(2);
        }
        Path modDir = Paths.get(args[0]);
        Path out = null;
        Path keepJava = null;
        Path apiJar = null;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "-o":
                    if (i + 1 >= args.length) { System.err.println("-o 后面要跟输出路径"); System.exit(2); }
                    out = Paths.get(args[++i]);
                    break;
                case "--keep-java":
                    if (i + 1 >= args.length) { System.err.println("--keep-java 后面要跟目录"); System.exit(2); }
                    keepJava = Paths.get(args[++i]);
                    break;
                case "--api-jar":
                    if (i + 1 >= args.length) { System.err.println("--api-jar 后面要跟 jar 路径"); System.exit(2); }
                    apiJar = Paths.get(args[++i]);
                    break;
                default:
                    System.err.println("不认识的参数: " + args[i]);
                    System.exit(2);
            }
        }
        if (apiJar == null) {
            try {
                apiJar = Paths.get(EplCompilerCli.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            } catch (Exception e) {
                System.err.println("找不到 E-Loader 的 jar 路径，请用 --api-jar 手动指定");
                System.exit(2);
            }
        }
        if (!Files.isRegularFile(apiJar)) {
            System.err.println("--api-jar 指向的路径不是文件: " + apiJar);
            System.err.println("请不要在 build/classes 目录下直接运行编译器，用 elc.sh 运行打包好的 dist/eloader.jar");
            System.exit(2);
        }
        try {
            EplCompiler.CompileResult r = EplCompiler.compile(modDir, out, apiJar, keepJava);
            System.out.println("编译成功");
            System.out.println("  模组编号: " + r.modId);
            System.out.println("  主类: " + r.mainClass);
            System.out.println("  入口子程序: " + r.entrySubroutine);
            System.out.println("  产物: " + r.elmod.toAbsolutePath());
        } catch (EplCompiler.CompileError e) {
            System.err.println("编译失败: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("编译失败（内部错误）: " + e);
            e.printStackTrace();
            System.exit(1);
        }
    }
}
