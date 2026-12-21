# E-Loader

> 面向 Minecraft 26.2 的易语言语法模组加载器。

E-Loader 把**易语言语法**作为自己的模组标准：模组源码是 `主程序.el`，用 `elc` 编译成 `.elmod` 包，再由 E-Loader 在 Minecraft 26.2 中加载、调用入口子程序、派发字节码钩子。

## 当前状态（0.1.1）

- 已在 **Minecraft 26.2 专用服务端** 与 **Minecraft 26.2 客户端**（Xvfb 虚拟显示 + Mesa 软件渲染）上跑通完整链路：`易语言源码 → elc 编译 → .elmod → 加载 → 入口子程序 → 易语言注册钩子 → MinecraftServer.tickServer / stopServer 与 Minecraft.tick / stop 回调 → 模组数据文件`。
- 支持**易语言核心语法子集**（见 [docs/易语言语法.md](docs/易语言语法.md)）：`.版本`、`.程序集`、`.全局变量`、`.子程序`、`.参数`、`.局部变量`、`.如果真`、`.如果 / .否则 / .如果结束`、`.计次循环首/尾`、`.判断循环首/尾`、`.循环判断首/尾`、`.变量循环首/尾`、`返回`、`跳出循环`、`到循环尾`、完整表达式与内置命令。
- 不做任何语法糖：变量必须声明、类型必须匹配、没有宏、没有可选参数、没有自动导入。难写就对了。
- 模组标准完全自研，**不兼容** Fabric / Forge / NeoForge 的描述符、入口点与 Mixin（按设计如此）。
- 目前接入 26.2 专用服务端与 26.2 客户端（离线用户名 `Dev`）；`1.21.1` 不实现，其他版本未接入。
- 客户端目前只在虚拟显示（Xvfb）+ 软件 OpenGL 下验证到标题界面/客户端主循环与自停；未验证进入单人存档或多人游戏，服务端列表不在验证范围内。
- 性能不是本项目目标：钩子派发、模组调用都走反射和字符串拼接，怎么慢怎么来，能跑就行。

## 快速开始

环境要求：

- JDK 17 或更高（运行 `elc` 编译器，需要 `javax.tools.JavaCompiler`，必须是 JDK 不是 JRE）
- JDK 25（Minecraft 26.2 服务端需要）
- `curl`、`unzip`
- Minecraft 26.2 服务端 jar（`server.jar`）

```bash
# 1. 构建 E-Loader（会顺便下载 ASM 9.8 到 libs/）
./build.sh

# 2. 编译示例易语言模组
./elc.sh examples/hello -o hello.elmod

# 3. 准备一个服务端运行目录
mkdir -p run/elmods
printf 'eula=true\n' > run/eula.txt
cp hello.elmod run/elmods/

# 4. 运行（需要服务端 jar 与 Java 25）
export ELOADER_MC_SERVER_JAR=/path/to/server-26.2.jar
./eloader.sh --run-dir run -- nogui
```

一次性的服务端真机冒烟测试（编译示例模组、启动 26.2 服务端、断言入口与钩子日志）：

```bash
./scripts/smoke-test.sh
```

客户端的准备与冒烟测试：

```bash
# 1. 下载 26.2 客户端运行文件（client.jar、68 个库与 natives、资源对象，约 600MB）
python3 scripts/fetch_client.py

# 2. 自己起一个虚拟显示（默认 :11），不要用现有桌面
#    脚本会在 :11 不可用时自动执行: Xvfb :11 -screen 0 1280x720x24 -ac +extension GLX +render -noreset &
#    默认用 Mesa 软件渲染（LIBGL_ALWAYS_SOFTWARE=1）
./scripts/smoke-test-client.sh

# 或者手动跑：
ELOADER_DISPLAY=:11 ./eloader.sh --run-dir run-client --client
```

## 易语言模组长什么样

`examples/hello/主程序.el`：

```epl
.版本 2
.程序集 你好世界

.子程序 入口
把这段话打印到服务器控制台里面去 (“[你好世界] 入口子程序被 E-Loader 调用了”)
把一个子程序挂到这个类的这个方法的这个方法开头上面去 (“net.minecraft.server.MinecraftServer”, “tickServer”, “每次服务器要算一整个游戏刻的时候”)

.子程序 每次服务器要算一整个游戏刻的时候
.局部变量 现在第几刻, 整数型
现在第几刻 ＝ 拿到这个服务器现在已经过去了多少个游戏刻 ()
.如果真 (现在第几刻 ％ 100 ＝ 0)
    把这段话打印到服务器控制台里面去 (“服务器已经跑了 ” ＋ 到文本 (现在第几刻) ＋ “ 个刻”)
.如果真结束
```

模组资料放在同目录的 `模组资料.ini`：

```ini
[模组身份证]
模组编号=com.eloader.example.hello
模组名字=你好世界
模组版本=0.1.0

[模组和游戏的结婚证]
需要的游戏版本=26.2

[模组入口点安排表]
启动入口子程序=入口
```

## 易语言可以直接调用的 E-Loader 命令

| 命令 | 说明 |
| --- | --- |
| `把这段话打印到服务器控制台里面去 (文本)` | 打印到控制台与 `logs/latest.log` |
| `信息框 (文本)`（内部实现名见文档） | 无窗口服务端环境下等同打印，返回 0 |
| `把一个子程序挂到这个类的这个方法的这个方法开头上面去 (类名, 方法名, 子程序名)` | 在目标方法开头插入回调 |
| `把一个子程序挂到这个类的这个方法的这个方法结尾上面去 (类名, 方法名, 子程序名)` | 在目标方法每个 return 之前插入回调 |
| `拿到当前正在加载的模组的唯一编号 ()` | 模组编号 |
| `拿到当前正在加载的模组外面显示的名字 ()` | 模组显示名 |
| `拿到当前正在加载的模组的版本号 ()` | 模组版本 |
| `拿到当前正在加载的模组的专用文件夹的绝对路径 ()` | `elmods-data/<编号>/` |
| `往当前模组的专用文件夹里面写一个文本文件 (文件名, 内容)` | UTF-8 写入，返回绝对路径 |
| `从当前模组的专用文件夹里面读一个文本文件 (文件名)` | UTF-8 读取，不存在返回空文本 |
| `拿到这个服务器现在已经过去了多少个游戏刻 ()` | 反射调用 `MinecraftServer#getTickCount` |
| `让这个服务器马上停下来 ()` | 反射调用 `MinecraftServer#halt(false)` |
| `让这个客户端马上停下来别玩了 ()` | 反射调用 `Minecraft#stop()`（客户端） |
| `拿到这个客户端现在是不是还在运行 ()` | 反射调用 `Minecraft#isRunning()`（客户端） |

另有 `到文本 / 到整数 / 到长整数 / 到小数 / 到逻辑 / 取文本长度 / 取文本左边 / 取文本右边 / 取文本中间 / 寻找文本 / 文本替换 / 延时 / 取现行时间戳 / 求余数 / 调试输出` 等内置命令。完整签名见 [docs/接口.md](docs/接口.md)。

## 工作原理（一句话版）

`eloader.sh` 用 `-javaagent:dist/eloader.jar` 启动 JVM，`ELoaderBootstrap` 先读 `elmods/*.elmod`、加载每个模组的主类并调用其入口子程序；模组在入口阶段调用 `把一个子程序挂到……` 把回调登记进 `HookRegistry`；随后引导 Minecraft 26.2 的 `net.minecraft.server.Main`（服务端模式）或 `net.minecraft.client.main.Main`（`--client` 模式）。当 `MinecraftServer` 等目标类第一次被加载时，Agent 的 `HookTransformer` 用 ASM 在方法头/尾插入对 `ELoaderHookRuntime.dispatch(key, this)` 的调用，派发器按当前模组上下文通过反射回调易语言子程序。

## 目录结构

```
build.sh                 构建 E-Loader（javac + jar，无 Gradle）
elc.sh                   易语言模组编译器入口
eloader.sh               启动器：Agent + 模组加载 + Minecraft 26.2 服务端/客户端（--client）
scripts/smoke-test.sh         服务端真机冒烟测试
scripts/smoke-test-client.sh  客户端真机冒烟测试（Xvfb :11 + 软件渲染）
scripts/fetch_client.py       下载 26.2 客户端运行文件
src/com/eloader/         源码
  agent/                 Java Agent 与 ASM 字节码改写
  api/                   易语言可调用的 E-Loader 命令（ELoader.java）
  core/                  引导、模组加载、命名与描述符
  epl/                   易语言词法/语法/生成器/编译器/CLI
  epl/runtime/           易语言运行时库
  hook/                  钩子注册表与派发器
examples/hello/          示例模组：入口 + 两个钩子 + 数据文件
examples/langtest/       示例模组：循环、分支、参数、返回值、全局变量
examples/clienthello/    示例模组：客户端 Minecraft.tick / stop 钩子，300 刻后自停
docs/                    语法、模组格式、架构、接口、验证记录
```

## 已知限制

- 只支持 Minecraft **26.2 专用服务端**（会改写的类与用到的 `tickServer` / `stopServer` / `getTickCount` / `halt` 均按 26.2 验证）。
- 一个模组只编译一个 `主程序.el`；不支持数组、自定义类型、窗口组件、`.DLL命令`、多文件、依赖声明。
- 钩子按“类名 + 方法裸名”匹配，同名重载会全部被改写；不支持构造函数与静态初始化块注入（变换器会跳过并打印日志）。
- 钩子必须在目标类加载前登记；入口子程序在 Minecraft 启动之前执行，因此入口里登记即可。
- `.elmod` 里的字节码就是普通 JVM 代码，只安装你信任的模组。
- 客户端验证环境为 Xvfb `:11` + Mesa 软件渲染 + 离线账号；玩家真实桌面、独显驱动、进入存档未验证。
- `1.21.1` 不实现。

## 路线图

- 更多钩子时机（方法调用前/后、字段读写）
- 进入存档 / 多人游戏的端到端验证
- 模组间依赖与加载顺序
- 事件系统与注册表 API（方块、物品）

## 许可

Apache License 2.0，见 [LICENSE](LICENSE)。
