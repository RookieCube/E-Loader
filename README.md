# E-Loader

<p align="center">
  <img src="assets/eloader-icon.svg" alt="E-Loader 图标" width="480">
</p>

> 面向 Minecraft 26.2 的易语言语法模组加载器。

E-Loader 把**易语言语法**作为自己的模组标准：模组源码是 `主程序.el`，用 `elc` 编译成 `.elmod` 包，再由 E-Loader 在 Minecraft 26.2 中加载、调用入口子程序、派发字节码钩子。

## 当前状态（2.11.0）

- 已在 **Minecraft 26.2 专用服务端** 与 **Minecraft 26.2 客户端**（Xvfb 虚拟显示 + Mesa 软件渲染）上跑通完整链路：`易语言源码 → elc 编译 → .elmod → 加载 → 入口子程序 → 易语言注册钩子 → MinecraftServer.tickServer / stopServer 与 Minecraft.tick / stop 回调 → 模组数据文件`。
- 支持**易语言核心语法子集**（见 [docs/易语言语法.md](docs/易语言语法.md)）：`.版本`、`.程序集`、`.程序集变量`、`.子程序`、`.参数`、`.局部变量`、`.如果真`、`.如果 / .否则 / .如果结束`、`.计次循环首/尾`、`.判断循环首/尾`、`.循环判断首/尾`、`.变量循环首/尾`、`返回`、`跳出循环`、`到循环尾`、完整表达式与内置命令。
- 不做任何语法糖：变量必须声明、类型必须匹配、没有宏、没有可选参数、没有自动导入。难写就对了。
- 模组标准完全自研，**不兼容** Fabric / Forge / NeoForge 的描述符、入口点与 Mixin（按设计如此）。
- 目前接入 26.2 专用服务端与 26.2 客户端（离线用户名 `Dev`）；`1.21.1` 不实现，其他版本未接入。
- 客户端目前只在虚拟显示（Xvfb）+ 软件 OpenGL 下验证到标题界面/客户端主循环与自停；未验证进入单人存档或多人游戏，服务端列表不在验证范围内。
- 性能不是本项目目标：钩子派发、模组调用都走反射和字符串拼接，怎么慢怎么来，能跑就行。

## v2.0.0 变更

- 公开接口统一改成易语言命名：getter `取 xxx`、setter `置 xxx`，其余用 `停`、`输出` 打头（见 [docs/接口.md](docs/接口.md)）。
- 语言层对齐真易语言伪指令：`.支持库`、`.程序集变量`、`.常量`、`.子程序 名, 返回类型, 公开, 说明`、`.参数 名, 类型, 可空, 说明`。
- 支持空参数占位：`信息框 (“内容”, 0, , )`；可空参数可以省略实参。
- 编译器错误改用易语言风格错误码（10001/10002/10003/10004/10005/10008/10033）。
- 旧的长句接口名全部移除（breaking change）；`信息框` 变为 4 参数（只有内容必填）。

## v2.1.0 变更

- EPL 数组：`.局部变量 列表, 文本型, , "0"`、`列表 [i]`、`取数组成员数`、`加入成员`、`清除数组`、数组参数。
- 新增 [docs/移植计划.md](docs/移植计划.md)：Sodium / Iris / JEI / Fabric API 的上游盘点、差距矩阵与 M0–M5 里程碑（M0 完成）。
- 尚未开始 Sodium / Iris / JEI / Fabric API 的功能移植，只完成前置盘点与数组支持。

## v2.2.0 变更

- 钩子上下文（M1a）：`取钩子宿主对象`、`取钩子参数个数`、`取钩子参数`、`置钩子参数`、`取钩子返回值`、`置钩子返回值`、`取钩子位置`。
- 头钩子改参数会在全部回调结束后写回方法局部变量；尾钩子可改返回值（按返回类型拆箱/强转）。
- 新增 `取服务器模组名 ()` 命令（演示尾钩子改返回值：vanilla → ELoader-测试版）。
- 新增 `examples/hooktest` 与 `scripts/smoke-test-hooks.sh`，真机验证宿主 / 参数 / 返回值上下文。
- 取消调用（头钩子提前返回）与字段读写拆到 M1b，尚未实现。

## v2.3.0 变更

- 钩子取消（M1b）：`取消调用 ()`（头钩子直接返回默认值）、`取消调用并返回 (值)`、`取钩子是否已取消 ()`。
- 头钩子注入改为带取消分支的字节码，变换器切换到 ASM `COMPUTE_FRAMES`（自写 `getCommonSuperClass`）。
- 新增 `取服务器版本 ()` 命令（演示尾钩子改返回值：26.2 → ELoader-26.2-测试版）。
- `examples/hooktest` 更新：getServerModName 头钩子取消调用，getServerVersion 尾钩子改返回值。
- 仍未做：方法调用前/后与字段读写的钩子时机（M1c）。

## v2.4.0 变更

- ELoader 支持库（Fabric API 子集，M2a）：`登记客户端刻事件`、`登记服务器刻事件`、`登记服务器停止事件`、`登记客户端停止事件`、`登记界面渲染事件`。
- 新增 `取模组资源文本 (路径)`；`elc` 会把模组目录的 `资源/` 原样打进 `.elmod`。
- 新增 `examples/eventtest` 与 `scripts/smoke-test-events.sh`（服务端事件 + 客户端事件 / 界面渲染 + 资源读取）。
- 未做（M2b）：按键注册、更多界面事件、注册表雏形。

## v2.5.0 变更

- ELoader 支持库（M2b）：`登记按键事件`（`KeyboardHandler#keyPress`）、`登记界面打开事件`（`Screen#init`）。
- 钩子上下文新增：`取当前按键键码 ()`、`取当前按键动作 ()`；新增通用反射命令 `调用无参方法 (对象, 方法名)`。
- 新增 `examples/keytest` 与 `scripts/smoke-test-keys.sh`：Xvfb `:11` + `xdotool` 发送真 `A` 键，易语言回调收到键码 65 后停客户端。
- 未做（M2c）：鼠标 / 更多界面事件、按键绑定注册表、内容注册表雏形。

## v2.6.0 变更

- ELoader 支持库（M2c）：`登记鼠标事件`（`MouseHandler#onButton`）、`取当前鼠标按键`、`取当前鼠标动作`。
- 按键绑定：`注册按键绑定 (键名字, 键码, 子程序名)`（加载器内部钩子分发，按键按下时调用本模组子程序）。
- 内容注册表雏形：`置注册表项`、`取注册表项`、`取注册表项个数`、`取注册表项键`（内存有序表，不碰 MC 注册表）。
- `examples/keytest` 与 `scripts/smoke-test-keys.sh` 更新：xdotool 点击鼠标 + A + B，B 触发绑定回调停客户端。
- M2（Fabric API 子集）到此告一段落；下一轮进入 M3（JEI 最小移植）。

## v2.7.0 变更

- 新增反射命令：`调用方法 (对象, 方法名, 参数数组)`、`取字段 (对象, 字段名)`、`置字段 (对象, 字段名, 值)`。
- 修复 `登记界面渲染事件`：改为 `Screen#extractRenderStateWithTooltipAndSubtitles` 的 **tail**，面板才能画在屏幕内容之上。
- 新增 `examples/jei`（JEI 简易移植，M3 最小可验证版）：注册表物品 / 配方、按 J 开关面板、渲染事件里用 `fill` + `text` 绘制；`scripts/smoke-test-jei.sh` 全通过。
- 26.2 绘制经验写进文档：`GuiGraphicsExtractor.text` 颜色是 ARGB（alpha=0 直接 return）；叠加前先 `nextStratum()`；截图见 [docs/jei-简易移植-截图.png](docs/jei-简易移植-截图.png)。
- 未做（M3b）：配方分类 / 翻页 / 搜索、物品图标、真实物品注册表。

## v2.8.0 变更

- JEI 简易移植增强（M3b）：8 个物品 3 页、`Right` / `Left` 翻页、`K` 在当前页内循环选择并黄色高亮、`J` 开关面板、关闭后示例自动停客户端。
- 截图：[第 2 页](docs/jei-第2页-截图.png)、[选中铁锭](docs/jei-选中物品-截图.png)。
- 修复：中文逻辑运算符 `且` / `或` / `非` 的词法 bug（此前无法使用）；`examples/langtest` 增加三条断言并纳入 `smoke-test.sh`。
- 未做（M3c）：搜索、配方分类、物品图标、真实物品注册表、鼠标点击选择。

## v2.9.0 变更

- Sodium 简易移植（M4）：`examples/sodium`。F8 切换性能模式（头钩子 `取消调用` 跳过 `TitleScreen/Screen#extractBackground`、`Screen#extractBlurredBackground`、`Screen#extractPanorama`），F9 退出测试。截图：[性能模式关](docs/sodium-性能模式-关.png) → [性能模式开](docs/sodium-性能模式-开.png)。
- Iris 简易移植（M5）：`examples/iris`。F7 切换着色器效果（全屏蓝紫滤镜 + 扫描线，渲染事件 tail + nextStratum + fill），检测同目录 Sodium 简易移植的注册表标记。截图：[着色器开](docs/iris-着色器-开.png)。
- 健壮性：`停客户端 ()` 不再要求先有 Minecraft 宿主钩子——派发时沿宿主继承链反射 `minecraft` 字段缓存客户端实例（Screen / KeyboardHandler 都有）。
- 新增 `scripts/smoke-test-sodium.sh`、`scripts/smoke-test-iris.sh`。
- 说明：两者都是最小可验证版：Sodium 只做了界面背景渲染跳过，Iris 只做了全屏滤镜效果；真正的 chunk 构建 / GPU 管线 / 着色器管线未移植。

## v2.10.0 变更

- 模组依赖声明：`模组资料.ini` 新增 `依赖的模组编号=id1,id2`；加载器先扫描全部描述符，再按依赖关系拓扑排序加载；缺失依赖 / 被依赖的模组未加载 / 循环依赖会被跳过并打印原因。
- `examples/iris` 声明依赖 `com.eloader.example.sodium`，日志断言 sodium 先于 iris 加载。
- 新命令：`取模组是否存在 (模组编号)`、`取已加载模组个数 ()`。
- 新增 `scripts/smoke-test-deps.sh`：hello + 一个依赖不存在的临时模组（缺失依赖被跳过，hello 照常加载）。

## v2.11.0 变更

- JEI 简易移植（M3c）新增搜索：`登记字符输入事件`（`KeyboardHandler#charTyped` head）、`取当前字符代码 ()`、核心命令 `字符 (代码)`。
- 按中文名或拼音过滤（8 个物品带拼音索引），Backspace 删除，翻页 / 选中基于过滤后的列表；标题显示页码与搜索词。截图：[搜索 tie](docs/jei-搜索-tie-截图.png)。
- 示例细节：可打印的绑定键（J / K）会先触发 keyPress 再触发 charTyped，用「刚按过功能键」标志吞掉对应字符。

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
.支持库 ELoader
.程序集 你好世界

.子程序 入口, , 公开
输出日志 (“[你好世界] 入口子程序被 E-Loader 调用了”)
置模组文本文件 (“启动过.txt”, “入口子程序在服务器启动之前跑过了” ＋ #换行符)
置钩子方法头 (“net.minecraft.server.MinecraftServer”, “tickServer”, “每次服务器要算一整个游戏刻的时候”)
置钩子方法尾 (“net.minecraft.server.MinecraftServer”, “stopServer”, “服务器马上要关掉的时候”)

.子程序 每次服务器要算一整个游戏刻的时候
.局部变量 现在第几刻, 整数型
现在第几刻 ＝ 取服务器游戏刻 ()
.如果真 (现在第几刻 ％ 100 ＝ 0)
    输出日志 (“[你好世界] 服务器已经跑了 ” ＋ 到文本 (现在第几刻) ＋ “ 个刻，模组编号是 ” ＋ 取模组编号 ())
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
| `输出日志 (文本)` | 打印到控制台与 `logs/latest.log` |
| `信息框 (内容, 图标, 标题, 返回按键)`（只有内容必填） | 无窗口服务端环境下打印到控制台，返回 0 |
| `置钩子方法头 (类名, 方法名, 子程序名)` | 在目标方法开头插入回调 |
| `置钩子方法尾 (类名, 方法名, 子程序名)` | 在目标方法每个 return 之前插入回调 |
| `取模组编号 ()` | 模组编号 |
| `取模组名字 ()` | 模组显示名 |
| `取模组版本 ()` | 模组版本 |
| `取模组目录 ()` | `elmods-data/<编号>/` |
| `置模组文本文件 (文件名, 内容)` | UTF-8 写入，返回绝对路径 |
| `取模组文本文件 (文件名)` | UTF-8 读取，不存在返回空文本 |
| `取服务器游戏刻 ()` | 反射调用 `MinecraftServer#getTickCount` |
| `停服务器 ()` | 反射调用 `MinecraftServer#halt(false)` |
| `停客户端 ()` | 反射调用 `Minecraft#stop()`（客户端） |
| `取客户端是否运行 ()` | 反射调用 `Minecraft#isRunning()`（客户端） |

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
examples/langtest/       示例模组：循环、分支、参数、返回值、全局变量、数组、逻辑运算
examples/clienthello/    示例模组：客户端 Minecraft.tick / stop 钩子，300 刻后自停
examples/hooktest/       钩子上下文：宿主 / 参数 / 返回值 / 取消调用
examples/eventtest/      事件与资源：生命周期、界面渲染、模组资源文本
examples/keytest/        键鼠事件、按键绑定、注册表
examples/jei/            JEI 简易移植：物品清单、翻页、选中高亮
examples/sodium/         Sodium 简易移植：F8 性能模式跳过界面背景
examples/iris/           Iris 简易移植：F7 着色器效果（滤镜 + 扫描线）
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

---

## 史诗级声明

E-Loader 是一个史诗级项目。下面这些没有一条是法律承诺，但每一条都写在了 README 里。

## 为什么是 E-Loader

- 它真的能跑：服务端与客户端都有真机日志，见 [docs/验证记录.md](docs/验证记录.md)。
- 它只支持易语言语法：这是模组标准，不是插件。
- 它不兼容任何其他加载器：描述符、入口点、钩子、目录名、配置格式全都不一样（按设计如此）。
- 它不提供语法糖：难写受着。
- 它的接口按易语言命名：`取 xxx`、`置 xxx`、`停 xxx`、`输出 xxx`（见 v2.0.0 变更）。
- 它的性能不在考虑范围内：用户说了「性能滚出去」。
- 它的文档比代码多：本 README 加上 `docs/` 里的文档已经超过代码行数，见 [docs/数据统计.md](docs/数据统计.md)。

## 设计原则（共 20 条）

1. 能跑就行。
2. 跑不了就修。
3. 修不了就写文档。
4. 写文档比修简单。
5. 能写两篇就写三篇。
6. 文档要互相引用。
7. 引用的文档可以不存在。
8. 接口名按易语言规矩：取、置、停、输出打头。
9. 名字要让易语言玩家一眼看明白。
10. 类型必须先声明。
11. 语法糖不是必需品，是敌人。
12. 性能是别人的事。
13. 反射是好朋友。
14. 一切皆可中文。
15. 不兼容不是缺点，是特色。
16. 1.21.1 是禁区。
17. 用户的桌面不能碰，自己的 Xvfb 可以起。
18. 能 `grep` 解决的事不要写测试框架。
19. 每次 amend 都是一个新的开始。
20. 如果以上原则有冲突，以第 3 条为准。

## 功能矩阵

| 功能 | 服务端 | 客户端 | 备注 |
| --- | --- | --- | --- |
| 易语言语法模组 | 是 | 是 | 见 [docs/易语言语法.md](docs/易语言语法.md) |
| `.elmod` 描述符 | 是 | 是 | 见 [docs/模组格式.md](docs/模组格式.md) |
| 入口子程序 | 是 | 是 | 见 [docs/接口.md](docs/接口.md) |
| 方法头钩子 | 是 | 是 | `MinecraftServer.tickServer` / `Minecraft.tick` |
| 方法尾钩子 | 是 | 是 | `MinecraftServer.stopServer` / `Minecraft.stop` |
| 构造器钩子 | 否 | 否 | 见 ADR-0015 |
| 钩子参数 | 否 | 否 | 见 ADR-0014 |
| 数据目录文件读写 | 是 | 是 | `elmods-data/<编号>/` |
| 服务器刻数 | 是 | 不适用 | 反射 `getTickCount` |
| 客户端刻数 | 不适用 | 否（自己数） | 示例用 `.程序集变量` |
| 主动停服 | 是 | 不适用 | `停服务器 ()` |
| 主动停客户端 | 不适用 | 是 | `停客户端 ()` |
| 进入存档 | 否 | 否 | 见 [docs/未实现清单.md](docs/未实现清单.md) |
| 兼容 Fabric 模组 | 否 | 否 | 见 ADR-0006 |
| 兼容 NeoForge 模组 | 否 | 否 | 见 ADR-0007 |
| 兼容 Forge 模组 | 否 | 否 | 见 ADR-0008 |
| 用 Mixin | 否 | 否 | 见 ADR-0009 |
| 支持 1.21.1 | 否 | 否 | 见 ADR-0042 |

## 版本支持矩阵

| 版本 | 服务端 | 客户端 | 状态 |
| --- | --- | --- | --- |
| 26.2 | ✅（冒烟） | ✅（冒烟，Xvfb :11 + Mesa） | 当前唯一版本 |
| 1.21.1 | ❌ | ❌ | 永不 |
| 26.1 | ❌ | ❌ | 没做 |
| 25.x 及更早 | ❌ | ❌ | 没做 |
| 27.x 及以后 | ❓ | ❓ | 别问 |

## 数据一览（没有来源）

| 指标 | 数值 |
| --- | --- |
| Java 源码行数 | 2,101 |
| 文档篇数 | 见 [docs/文档索引.md](docs/文档索引.md) |
| Git 提交 | 8 次（其中 3 次是 amend） |
| 已知问题 | 见 [docs/已知问题.md](docs/已知问题.md) |
| 未实现功能 | 见 [docs/未实现清单.md](docs/未实现清单.md) |
| 未验证事项 | 见 [docs/未验证清单.md](docs/未验证清单.md) |
| 支持的游戏版本 | 1 个 |
| 兼容的其他加载器 | 0 个 |
| Star | 0（截至写文档时） |
| 爱发电入口 | 0 个（见 [docs/赞助.md](docs/赞助.md)） |

## 技术架构（ASCII 版）

```
+-------------------------------------------------------------+
|                       Minecraft 26.2                        |
|      net.minecraft.server.Main   /   net.minecraft.client   |
|                        .main.Main                            |
+-----------------------------+-------------------------------+
                              ^
                              | 反射调用
+-----------------------------+-------------------------------+
|                   ELoadersBootstrap (ELoaderBootstrap)     |
|  boot(runDir) -> elmods/*.elmod -> entry subroutine        |
+-----------------------------+-------------------------------+
                              |
      +-----------------------+----------------------+
      |                                              |
+-----v------+                                 +-----v------+
|  EplParser | -> EplAst -> JavaGenerator       |  HookRegistry |
|  (600 行)  | -> javac  -> DaiMa.class        |  (登记表)     |
+------------+                                 +------+-------+
                                                      |
+-----------------------------------------------------v-------+
|  ELoaderHookRuntime.dispatch(key, this) -- 反射调用子程序     |
+-------------------------------------------------------------+
|  HookTransformer (ASM): LDC key; ALOAD 0; INVOKESTATIC        |
+-------------------------------------------------------------+
```

更多图见 [docs/架构.md](docs/架构.md)、[docs/设计文档/](docs/设计文档/)、[docs/决策记录/](docs/决策记录/)。

## 常见问题（节选）

完整的在 [docs/常见问题.md](docs/常见问题.md)。

- **问：能加载 Fabric 模组吗？** 答：不能，也不打算。
- **问：为什么我的模组放进 mods/ 不加载？** 答：目录叫 elmods/。
- **问：性能怎么样？** 答：性能滚出去了。
- **问：为什么接口名这么长？** 答：用户要求的，见 ADR-0004。
- **问：支持 1.21.1 吗？** 答：不支持，见 ADR-0042。
- **问：为什么客户端在 :11 上？** 答：那是我自己的 Xvfb，你的桌面在 :1，不要对比。
- **问：为什么文档这么多？** 答：用户让的。
- **问：为什么还有 XP 文档？** 答：见 [docs/开发者的xp.md](docs/开发者的xp.md)。
- **问：怎么贡献？** 答：没有工资，见 [docs/招募.md](docs/招募.md)。

## 路线图（2026–2099）

| 年份 | 目标 |
| --- | --- |
| 2026 | 服务端跑通、客户端跑通、文档超过代码 |
| 2027 | 更多钩子时机 |
| 2028 | 进入存档 |
| 2030 | 模组依赖 |
| 2035 | 性能优化 |
| 2040 | 事件系统 |
| 2099 | 1.0.0 |

详见 [docs/路线图.md](docs/路线图.md)。

## 贡献指南（没有）

我们欢迎所有贡献，前提是：

- 不提交 1.21.1 适配；
- 不提交性能优化；
- 不提交语法糖；
- 不提交会删文档的 PR；
- 提交前先把 [docs/交接文档/README.md](docs/交接文档/README.md) 读一遍；
- 提交后把 [docs/交接文档/](docs/交接文档/) 再写一份。

## 致谢

- 作者（人类，会中文）。
- 终端一个。
- AI 若干（名字已忘）。
- 显示器一台。
- Xvfb `:11`。
- 所有读到这里的你。

## 文档大全

> 自动生成，链接大半有效（小半是故意的）。

- [docs/文档索引.md](docs/文档索引.md) — 全部文档的索引
- [docs/开发者的xp.md](docs/开发者的xp.md) — 开发者的 XP（正式文档）

- [docs/不存在的文档.md](docs/不存在的文档.md) — 不存在的文档
- [docs/为什么不支持1.21.1.md](docs/为什么不支持1.21.1.md) — 为什么不支持 1.21.1
- [docs/为什么不用Gradle.md](docs/为什么不用Gradle.md) — 为什么不用 Gradle
- [docs/为什么不用Mixin.md](docs/为什么不用Mixin.md) — 为什么不用 Mixin
- [docs/为什么写文档.md](docs/为什么写文档.md) — 为什么写文档.md
- [docs/为什么客户端要Xvfb.md](docs/为什么客户端要Xvfb.md) — 为什么客户端要跑在 Xvfb :11
- [docs/为什么性能这么差.md](docs/为什么性能这么差.md) — 为什么性能这么差
- [docs/为什么接口名这么长.md](docs/为什么接口名这么长.md) — 为什么接口名这么长
- [docs/为什么模组放elmods.md](docs/为什么模组放elmods.md) — 为什么模组放 elmods
- [docs/为什么没有语法糖.md](docs/为什么没有语法糖.md) — 为什么没有语法糖
- [docs/为什么账号叫Dev.md](docs/为什么账号叫Dev.md) — 为什么账号叫 Dev
- [docs/交接文档/README.md](docs/交接文档/README.md) — 交接文档索引
- [docs/交接文档/handoff-01.md](docs/交接文档/handoff-01.md) — 交接文档 第 1 班
- [docs/交接文档/handoff-02.md](docs/交接文档/handoff-02.md) — 交接文档 第 2 班
- [docs/交接文档/handoff-03.md](docs/交接文档/handoff-03.md) — 交接文档 第 3 班
- [docs/交接文档/handoff-04.md](docs/交接文档/handoff-04.md) — 交接文档 第 4 班
- [docs/交接文档/handoff-05.md](docs/交接文档/handoff-05.md) — 交接文档 第 5 班
- [docs/交接文档/handoff-06.md](docs/交接文档/handoff-06.md) — 交接文档 第 6 班
- [docs/交接文档/handoff-07.md](docs/交接文档/handoff-07.md) — 交接文档 第 7 班
- [docs/交接文档/handoff-08.md](docs/交接文档/handoff-08.md) — 交接文档 第 8 班
- [docs/交接文档/handoff-09.md](docs/交接文档/handoff-09.md) — 交接文档 第 9 班
- [docs/交接文档/handoff-10.md](docs/交接文档/handoff-10.md) — 交接文档 第 10 班
- [docs/交接文档/handoff-11.md](docs/交接文档/handoff-11.md) — 交接文档 第 11 班
- [docs/交接文档/handoff-12.md](docs/交接文档/handoff-12.md) — 交接文档 第 12 班
- [docs/从入门到入土.md](docs/从入门到入土.md) — 从入门到入土
- [docs/代码规范.md](docs/代码规范.md) — 代码规范
- [docs/会议记录/README.md](docs/会议记录/README.md) — 会议记录索引
- [docs/会议记录/meeting-001.md](docs/会议记录/meeting-001.md) — E-Loader 项目例会（第 1 次）
- [docs/会议记录/meeting-002.md](docs/会议记录/meeting-002.md) — E-Loader 项目例会（第 2 次）
- [docs/会议记录/meeting-003.md](docs/会议记录/meeting-003.md) — E-Loader 项目例会（第 3 次）
- [docs/会议记录/meeting-004.md](docs/会议记录/meeting-004.md) — E-Loader 项目例会（第 4 次）
- [docs/会议记录/meeting-005.md](docs/会议记录/meeting-005.md) — E-Loader 项目例会（第 5 次）
- [docs/会议记录/meeting-006.md](docs/会议记录/meeting-006.md) — E-Loader 项目例会（第 6 次）
- [docs/会议记录/meeting-007.md](docs/会议记录/meeting-007.md) — E-Loader 项目例会（第 7 次）
- [docs/会议记录/meeting-008.md](docs/会议记录/meeting-008.md) — E-Loader 项目例会（第 8 次）
- [docs/兼容性报告.md](docs/兼容性报告.md) — 兼容性报告
- [docs/决策记录/ADR-0001.md](docs/决策记录/ADR-0001.md) — ADR-0001：项目命名为 E-Loader
- [docs/决策记录/ADR-0002.md](docs/决策记录/ADR-0002.md) — ADR-0002：不使用 Gradle
- [docs/决策记录/ADR-0003.md](docs/决策记录/ADR-0003.md) — ADR-0003：不做任何语法糖
- [docs/决策记录/ADR-0004.md](docs/决策记录/ADR-0004.md) — ADR-0004：接口名尽可能长
- [docs/决策记录/ADR-0005.md](docs/决策记录/ADR-0005.md) — ADR-0005：性能不作为目标
- [docs/决策记录/ADR-0006.md](docs/决策记录/ADR-0006.md) — ADR-0006：不兼容 Fabric 描述符
- [docs/决策记录/ADR-0007.md](docs/决策记录/ADR-0007.md) — ADR-0007：不兼容 NeoForge
- [docs/决策记录/ADR-0008.md](docs/决策记录/ADR-0008.md) — ADR-0008：不兼容 Forge
- [docs/决策记录/ADR-0009.md](docs/决策记录/ADR-0009.md) — ADR-0009：不实现 Mixin
- [docs/决策记录/ADR-0010.md](docs/决策记录/ADR-0010.md) — ADR-0010：用 ASM 自己注入字节码
- [docs/决策记录/ADR-0011.md](docs/决策记录/ADR-0011.md) — ADR-0011：模组目录叫 elmods
- [docs/决策记录/ADR-0012.md](docs/决策记录/ADR-0012.md) — ADR-0012：描述符用 INI 风格
- [docs/决策记录/ADR-0013.md](docs/决策记录/ADR-0013.md) — ADR-0013：易语言源码先生成 Java 再编译
- [docs/决策记录/ADR-0014.md](docs/决策记录/ADR-0014.md) — ADR-0014：钩子回调必须无参
- [docs/决策记录/ADR-0015.md](docs/决策记录/ADR-0015.md) — ADR-0015：不支持构造器注入
- [docs/决策记录/ADR-0016.md](docs/决策记录/ADR-0016.md) — ADR-0016：先验证服务端再验证客户端
- [docs/决策记录/ADR-0017.md](docs/决策记录/ADR-0017.md) — ADR-0017：客户端验证使用自己的 Xvfb :11
- [docs/决策记录/ADR-0018.md](docs/决策记录/ADR-0018.md) — ADR-0018：默认离线账号叫 Dev
- [docs/决策记录/ADR-0019.md](docs/决策记录/ADR-0019.md) — ADR-0019：版本号从 0.1.0 开始
- [docs/决策记录/ADR-0020.md](docs/决策记录/ADR-0020.md) — ADR-0020：文档必须比代码多
- [docs/决策记录/ADR-0021.md](docs/决策记录/ADR-0021.md) — ADR-0021：文档之间必须互相引用
- [docs/决策记录/ADR-0022.md](docs/决策记录/ADR-0022.md) — ADR-0022：开发者的 XP 是正式文档
- [docs/决策记录/ADR-0023.md](docs/决策记录/ADR-0023.md) — ADR-0023：本 ADR 讨论怎样写 ADR
- [docs/决策记录/ADR-0024.md](docs/决策记录/ADR-0024.md) — ADR-0024：关于要不要删除无用文档
- [docs/决策记录/ADR-0025.md](docs/决策记录/ADR-0025.md) — ADR-0025：关于要不要停止写文档
- [docs/决策记录/ADR-0042.md](docs/决策记录/ADR-0042.md) — ADR-0042：永远不实现 1.21.1
- [docs/决策记录/ADR-0043.md](docs/决策记录/ADR-0043.md) — ADR-0043：公开接口改用易语言 取/置 命名风格
- [docs/决策记录/ADR-0999.md](docs/决策记录/ADR-0999.md) — ADR-0999：所有编号跳到 0042 和 0999
- [docs/决策记录/README.md](docs/决策记录/README.md) — 决策记录索引
- [docs/参考文献.md](docs/参考文献.md) — 参考文献
- [docs/发布说明-v0.1.0.md](docs/发布说明-v0.1.0.md) — E-Loader 0.1.0 发布说明
- [docs/发布说明-v0.1.1.md](docs/发布说明-v0.1.1.md) — E-Loader 0.1.1 发布说明
- [docs/发布说明-v2.0.0.md](docs/发布说明-v2.0.0.md) — E-Loader 2.0.0 发布说明
- [docs/发布说明-v2.1.0.md](docs/发布说明-v2.1.0.md) — E-Loader 2.1.0 发布说明
- [docs/发布说明-v2.10.0.md](docs/发布说明-v2.10.0.md) — E-Loader 2.10.0 发布说明
- [docs/发布说明-v2.11.0.md](docs/发布说明-v2.11.0.md) — E-Loader 2.11.0 发布说明
- [docs/发布说明-v2.2.0.md](docs/发布说明-v2.2.0.md) — E-Loader 2.2.0 发布说明
- [docs/发布说明-v2.3.0.md](docs/发布说明-v2.3.0.md) — E-Loader 2.3.0 发布说明
- [docs/发布说明-v2.4.0.md](docs/发布说明-v2.4.0.md) — E-Loader 2.4.0 发布说明
- [docs/发布说明-v2.5.0.md](docs/发布说明-v2.5.0.md) — E-Loader 2.5.0 发布说明
- [docs/发布说明-v2.6.0.md](docs/发布说明-v2.6.0.md) — E-Loader 2.6.0 发布说明
- [docs/发布说明-v2.7.0.md](docs/发布说明-v2.7.0.md) — E-Loader 2.7.0 发布说明
- [docs/发布说明-v2.8.0.md](docs/发布说明-v2.8.0.md) — E-Loader 2.8.0 发布说明
- [docs/发布说明-v2.9.0.md](docs/发布说明-v2.9.0.md) — E-Loader 2.9.0 发布说明
- [docs/命名规范.md](docs/命名规范.md) — 命名规范
- [docs/安全审计报告.md](docs/安全审计报告.md) — 安全审计报告
- [docs/已知问题.md](docs/已知问题.md) — 已知问题
- [docs/常见问题.md](docs/常见问题.md) — 常见问题
- [docs/开发者的xp.md](docs/开发者的xp.md) — 开发者的 XP
- [docs/彩蛋.md](docs/彩蛋.md) — 彩蛋
- [docs/性能测试报告.md](docs/性能测试报告.md) — 性能测试报告
- [docs/技术债.md](docs/技术债.md) — 技术债
- [docs/招募.md](docs/招募.md) — 招募
- [docs/接口.md](docs/接口.md) — 易语言可调用的接口
- [docs/数据统计.md](docs/数据统计.md) — 数据统计
- [docs/文档规范.md](docs/文档规范.md) — 文档规范
- [docs/时间线.md](docs/时间线.md) — 时间线
- [docs/易语言语法.md](docs/易语言语法.md) — 易语言语法（E-Loader 2.0 核心子集）
- [docs/未实现清单.md](docs/未实现清单.md) — 未实现清单
- [docs/未知问题.md](docs/未知问题.md) — 未知问题
- [docs/未验证清单.md](docs/未验证清单.md) — 未验证清单
- [docs/本文档的文档.md](docs/本文档的文档.md) — 本文档的文档
- [docs/术语表.md](docs/术语表.md) — 术语表
- [docs/架构.md](docs/架构.md) — 架构
- [docs/架构疑点.md](docs/架构疑点.md) — 架构疑点
- [docs/模组格式.md](docs/模组格式.md) — 模组格式（.elmod）
- [docs/测试策略.md](docs/测试策略.md) — 测试策略
- [docs/玄学调试.md](docs/玄学调试.md) — 玄学调试
- [docs/移植计划.md](docs/移植计划.md) — 移植计划：把 Sodium / Iris / JEI / Fabric API 搬到 E-Loader
- [docs/竞品观察.md](docs/竞品观察.md) — 竞品观察
- [docs/设计文档/内存模型.md](docs/设计文档/内存模型.md) — 内存模型
- [docs/设计文档/命名空间设计.md](docs/设计文档/命名空间设计.md) — 命名空间设计
- [docs/设计文档/模组生命周期.md](docs/设计文档/模组生命周期.md) — 模组生命周期
- [docs/设计文档/线程模型.md](docs/设计文档/线程模型.md) — 线程模型
- [docs/设计文档/编译器设计.md](docs/设计文档/编译器设计.md) — 编译器设计
- [docs/设计文档/钩子设计.md](docs/设计文档/钩子设计.md) — 钩子设计
- [docs/设计文档/错误处理哲学.md](docs/设计文档/错误处理哲学.md) — 错误处理哲学
- [docs/赞助.md](docs/赞助.md) — 赞助
- [docs/路线图.md](docs/路线图.md) — 路线图
- [docs/验证记录.md](docs/验证记录.md) — 验证记录
- [docs/黑话词典.md](docs/黑话词典.md) — 黑话词典

## 免责声明

本项目的文档不构成任何承诺。本项目的代码不构成任何保证。本项目的 XP 不构成任何暗示。

详见 [docs/开发者的xp.md](docs/开发者的xp.md)、[docs/常见问题.md](docs/常见问题.md)、[docs/从入门到入土.md](docs/从入门到入土.md)。