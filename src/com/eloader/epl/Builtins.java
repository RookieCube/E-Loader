package com.eloader.epl;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Builtins {
    private Builtins() {}

    public static final class Def {
        public final String eplName;
        public final EplType ret;
        public final String owner;
        public final String javaName;
        public final EplType[] params;
        public Def(String eplName, EplType ret, String owner, String javaName, EplType... params) {
            this.eplName = eplName; this.ret = ret; this.owner = owner; this.javaName = javaName; this.params = params;
        }
    }

    private static final Map<String, Def> BY_NAME = new LinkedHashMap<>();

    private static void add(String eplName, EplType ret, String owner, String javaName, EplType... params) {
        BY_NAME.put(eplName, new Def(eplName, ret, owner, javaName, params));
    }

    public static Def get(String name) { return BY_NAME.get(name); }
    public static boolean contains(String name) { return BY_NAME.containsKey(name); }
    public static Collection<Def> all() { return BY_NAME.values(); }

    static {
        EplType I = EplType.INT, L = EplType.LONG, D = EplType.DOUBLE, B = EplType.BOOL, T = EplType.TEXT, A = EplType.ANY, V = EplType.VOID;
        String R = "EplRuntime";
        String E = "com.eloader.api.ELoader";

        add("到文本", T, R, "到文本", A);
        add("到整数", I, R, "到整数", A);
        add("到长整数", L, R, "到长整数", A);
        add("到小数", D, R, "到小数", A);
        add("到逻辑", B, R, "到逻辑", A);
        add("取文本长度", I, R, "取文本长度", T);
        add("取文本左边", T, R, "取文本左边", T, I);
        add("取文本右边", T, R, "取文本右边", T, I);
        add("取文本中间", T, R, "取文本中间", T, I, I);
        add("寻找文本", I, R, "寻找文本", T, T);
        add("文本替换", T, R, "文本替换", T, T, T);
        add("延时", V, R, "延时", I);
        add("取现行时间戳", L, R, "取现行时间戳");
        add("求余数", I, R, "求余数", I, I);

        add("信息框", I, E, "弹出一个信息框但是服务器没有窗口所以只能打印到控制台", T);
        add("调试输出", V, E, "调试输出", A);
        add("把这段话打印到服务器控制台里面去", V, E, "把这段话打印到服务器控制台里面去", T);
        add("把一个子程序挂到这个类的这个方法的这个方法开头上面去", V, E, "把一个子程序挂到这个类的这个方法的这个方法开头上面去", T, T, T);
        add("把一个子程序挂到这个类的这个方法的这个方法结尾上面去", V, E, "把一个子程序挂到这个类的这个方法的这个方法结尾上面去", T, T, T);
        add("拿到当前正在加载的模组的唯一编号", T, E, "拿到当前正在加载的模组的唯一编号");
        add("拿到当前正在加载的模组外面显示的名字", T, E, "拿到当前正在加载的模组外面显示的名字");
        add("拿到当前正在加载的模组的版本号", T, E, "拿到当前正在加载的模组的版本号");
        add("拿到当前正在加载的模组的专用文件夹的绝对路径", T, E, "拿到当前正在加载的模组的专用文件夹的绝对路径");
        add("往当前模组的专用文件夹里面写一个文本文件", T, E, "往当前模组的专用文件夹里面写一个文本文件", T, T);
        add("从当前模组的专用文件夹里面读一个文本文件", T, E, "从当前模组的专用文件夹里面读一个文本文件", T);
        add("拿到这个服务器现在已经过去了多少个游戏刻", I, E, "拿到这个服务器现在已经过去了多少个游戏刻");
        add("让这个服务器马上停下来", V, E, "让这个服务器马上停下来");
        add("让这个客户端马上停下来别玩了", V, E, "让这个客户端马上停下来别玩了");
        add("拿到这个客户端现在是不是还在运行", B, E, "拿到这个客户端现在是不是还在运行");
    }
}
