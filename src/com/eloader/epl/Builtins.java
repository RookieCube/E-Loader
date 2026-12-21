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
        public final int required;
        public Def(String eplName, EplType ret, String owner, String javaName, int required, EplType... params) {
            this.eplName = eplName; this.ret = ret; this.owner = owner; this.javaName = javaName;
            this.required = required; this.params = params;
        }
    }

    private static final Map<String, Def> BY_NAME = new LinkedHashMap<>();

    private static void add(String eplName, EplType ret, String owner, String javaName, EplType... params) {
        addReq(eplName, ret, owner, javaName, params.length, params);
    }

    private static void addReq(String eplName, EplType ret, String owner, String javaName, int required, EplType... params) {
        BY_NAME.put(eplName, new Def(eplName, ret, owner, javaName, required, params));
    }

    public static Def get(String name) { return BY_NAME.get(name); }
    public static boolean contains(String name) { return BY_NAME.containsKey(name); }
    public static Collection<Def> all() { return BY_NAME.values(); }

    static {
        EplType I = EplType.INT, L = EplType.LONG, D = EplType.DOUBLE, B = EplType.BOOL, T = EplType.TEXT, A = EplType.ANY, V = EplType.VOID;
        String R = "EplRuntime";
        String E = "com.eloader.api.ELoader";

        // 核心支持库（通用命令）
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
        add("字符", T, R, "字符", I);
        add("取数组成员数", I, R, "取数组成员数", A);
        add("加入成员", V, R, "加入成员", A, A);
        add("清除数组", V, R, "清除数组", A);

        // 核心支持库里的窗口命令：服务器没有窗口，只能打到控制台
        addReq("信息框", I, E, "信息框", 1, T, I, T, I);
        add("调试输出", V, E, "调试输出", A);

        // E-Loader 支持库：取 / 置 / 停 / 输出 风格
        add("输出日志", V, E, "输出日志", T);
        add("置钩子方法头", V, E, "置钩子方法头", T, T, T);
        add("置钩子方法尾", V, E, "置钩子方法尾", T, T, T);
        add("取模组编号", T, E, "取模组编号");
        add("取模组名字", T, E, "取模组名字");
        add("取模组版本", T, E, "取模组版本");
        add("取模组是否存在", B, E, "取模组是否存在", T);
        add("取已加载模组个数", I, E, "取已加载模组个数");
        add("取模组目录", T, E, "取模组目录");
        add("置模组文本文件", T, E, "置模组文本文件", T, T);
        add("取模组文本文件", T, E, "取模组文本文件", T);
        add("取服务器游戏刻", I, E, "取服务器游戏刻");
        add("停服务器", V, E, "停服务器");
        add("停客户端", V, E, "停客户端");
        add("取客户端是否运行", B, E, "取客户端是否运行");
        add("取服务器模组名", T, E, "取服务器模组名");
        add("取钩子宿主对象", A, E, "取钩子宿主对象");
        add("取钩子参数个数", I, E, "取钩子参数个数");
        add("取钩子参数", A, E, "取钩子参数", I);
        add("置钩子参数", V, E, "置钩子参数", I, A);
        add("取钩子返回值", A, E, "取钩子返回值");
        add("置钩子返回值", V, E, "置钩子返回值", A);
        add("取钩子位置", T, E, "取钩子位置");
        add("取服务器版本", T, E, "取服务器版本");
        add("取消调用", V, E, "取消调用");
        add("取消调用并返回", V, E, "取消调用并返回", A);
        add("取钩子是否已取消", B, E, "取钩子是否已取消");
        add("登记客户端刻事件", V, E, "登记客户端刻事件", T);
        add("登记服务器刻事件", V, E, "登记服务器刻事件", T);
        add("登记服务器停止事件", V, E, "登记服务器停止事件", T);
        add("登记客户端停止事件", V, E, "登记客户端停止事件", T);
        add("登记界面渲染事件", V, E, "登记界面渲染事件", T);
        add("取模组资源文本", T, E, "取模组资源文本", T);
        add("登记按键事件", V, E, "登记按键事件", T);
        add("登记界面打开事件", V, E, "登记界面打开事件", T);
        add("调用无参方法", A, E, "调用无参方法", A, T);
        add("取当前按键键码", I, E, "取当前按键键码");
        add("取当前按键动作", I, E, "取当前按键动作");
        add("登记字符输入事件", V, E, "登记字符输入事件", T);
        add("取当前字符代码", I, E, "取当前字符代码");
        add("登记鼠标事件", V, E, "登记鼠标事件", T);
        add("取当前鼠标按键", I, E, "取当前鼠标按键");
        add("取当前鼠标动作", I, E, "取当前鼠标动作");
        add("注册按键绑定", V, E, "注册按键绑定", T, I, T);
        add("置注册表项", V, E, "置注册表项", T, T, A);
        add("取注册表项", A, E, "取注册表项", T, T);
        add("取注册表项个数", I, E, "取注册表项个数", T);
        add("取注册表项键", T, E, "取注册表项键", T, I);
        add("调用方法", A, E, "调用方法", A, T, A);
        add("取字段", A, E, "取字段", A, T);
        add("置字段", V, E, "置字段", A, T, A);
    }
}
