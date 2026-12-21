package com.eloader.epl;

import com.eloader.core.ModDescriptor;
import com.eloader.core.ModNaming;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class EplCompiler {
    public static final class CompileError extends RuntimeException {
        public CompileError(String message) { super(message); }
    }

    public static final class CompileResult {
        public final Path elmod;
        public final String modId;
        public final String mainClass;
        public final String entrySubroutine;
        CompileResult(Path elmod, String modId, String mainClass, String entrySubroutine) {
            this.elmod = elmod; this.modId = modId; this.mainClass = mainClass; this.entrySubroutine = entrySubroutine;
        }
    }

    public static CompileResult compile(Path modDir, Path outElmod, Path apiJar, Path keepJavaDir) throws IOException {
        Path descFile = modDir.resolve("模组资料.ini");
        if (!Files.isRegularFile(descFile)) throw new CompileError("模组目录里缺少 模组资料.ini: " + modDir);
        Map<String, String> cfg;
        try {
            cfg = ModDescriptor.parse(Files.readString(descFile, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new CompileError("读 模组资料.ini 失败: " + e.getMessage());
        }
        String id, version, entry;
        try {
            id = ModDescriptor.require(cfg, "模组编号");
            version = ModDescriptor.require(cfg, "模组版本");
            entry = ModDescriptor.require(cfg, "启动入口子程序");
            ModDescriptor.require(cfg, "需要的游戏版本");
        } catch (IllegalArgumentException e) {
            throw new CompileError(e.getMessage());
        }
        if (!ModNaming.isValidId(id)) throw new CompileError("模组编号只能由字母、数字、点、下划线、减号组成，以字母或数字开头，最长 64: " + id);
        if (!version.matches("[0-9A-Za-z._+-]{1,32}")) throw new CompileError("模组版本号格式不对: " + version);

        Path srcFile = modDir.resolve("主程序.el");
        if (!Files.isRegularFile(srcFile)) throw new CompileError("模组目录里缺少 主程序.el: " + modDir);
        String source = Files.readString(srcFile, StandardCharsets.UTF_8);

        EplAst.Program program;
        try {
            program = new EplParser().parse(source);
        } catch (EplParser.ParseError e) {
            throw new CompileError(e.getMessage());
        }
        EplAst.Subroutine entrySub = null;
        for (EplAst.Subroutine s : program.subroutines) {
            if (s.name.equals(entry)) { entrySub = s; break; }
        }
        if (entrySub == null) throw new CompileError("模组资料里的 启动入口子程序 在 主程序.el 里找不到: " + entry);
        if (!entrySub.params.isEmpty()) throw new CompileError("入口子程序不能有参数: " + entry);

        String javaSrc;
        try {
            javaSrc = new JavaGenerator(program, id).generate();
        } catch (JavaGenerator.GenError e) {
            throw new CompileError(e.getMessage());
        }

        String mainClass = ModNaming.mainClass(id);
        Path tmp = Files.createTempDirectory("eloader-elc");
        Path javaDir = tmp.resolve("src");
        Files.createDirectories(javaDir);
        Path javaFile = javaDir.resolve("DaiMa.java");
        Files.writeString(javaFile, javaSrc, StandardCharsets.UTF_8);
        if (keepJavaDir != null) {
            Files.createDirectories(keepJavaDir);
            Files.writeString(keepJavaDir.resolve("DaiMa.java"), javaSrc, StandardCharsets.UTF_8);
        }
        Path classesDir = tmp.resolve("classes");
        Files.createDirectories(classesDir);
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        if (jc == null) throw new CompileError("当前运行的 Java 不是 JDK，找不到 Java 编译器");
        DiagnosticCollector<JavaFileObject> diags = new DiagnosticCollector<>();
        boolean ok;
        try (StandardJavaFileManager fm = jc.getStandardFileManager(diags, null, StandardCharsets.UTF_8)) {
            List<String> opts = List.of("-encoding", "UTF-8", "-classpath", apiJar.toAbsolutePath().toString(),
                    "-d", classesDir.toString(), "--release", "17");
            Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromPaths(List.of(javaFile));
            ok = Boolean.TRUE.equals(jc.getTask(null, fm, diags, opts, null, units).call());
        }
        if (!ok) {
            StringBuilder sb = new StringBuilder("编译生成出来的 Java 代码失败（这通常是易语言代码的类型不对）:");
            for (Diagnostic<? extends JavaFileObject> d : diags.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) {
                    sb.append("\n  ").append(d.getMessage(null));
                }
            }
            throw new CompileError(sb.toString());
        }
        Path classFile = classesDir.resolve(mainClass.replace('.', '/') + ".class");
        if (!Files.isRegularFile(classFile)) throw new CompileError("编译没有产出主类: " + mainClass);
        if (outElmod == null) {
            outElmod = modDir.resolve("build").resolve(id + ".elmod");
        }
        if (outElmod.toAbsolutePath().getParent() != null) Files.createDirectories(outElmod.toAbsolutePath().getParent());
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(outElmod))) {
            put(zos, "META-INF/eloader.ini", Files.readAllBytes(descFile));
            put(zos, mainClass.replace('.', '/') + ".class", Files.readAllBytes(classFile));
            put(zos, "源码/主程序.el", source.getBytes(StandardCharsets.UTF_8));
            Path resDir = modDir.resolve("资源");
            if (Files.isDirectory(resDir)) {
                try (Stream<Path> walk = Files.walk(resDir)) {
                    List<Path> resFiles = walk.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
                    for (Path f : resFiles) {
                        String rel = resDir.relativize(f).toString().replace('\\', '/');
                        put(zos, rel, Files.readAllBytes(f));
                    }
                }
            }
        }
        deleteTree(tmp);
        return new CompileResult(outElmod, id, mainClass, entry);
    }

    private static void put(ZipOutputStream zos, String name, byte[] data) throws IOException {
        ZipEntry e = new ZipEntry(name);
        zos.putNextEntry(e);
        zos.write(data);
        zos.closeEntry();
    }

    private static void deleteTree(Path dir) {
        try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }
}
