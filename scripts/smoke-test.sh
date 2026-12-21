#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ ! -f "${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}" ]; then
  echo "找不到 Minecraft 26.2 服务端 jar。请设置 ELOADER_MC_SERVER_JAR 或把它放到 .work/mc262/server.jar" >&2
  exit 2
fi

./build.sh
RUN="$ROOT/.work/smoke-test"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
printf 'eula=true\n' > "$RUN/eula.txt"
./elc.sh examples/hello -o "$RUN/elmods/hello.elmod" >/dev/null
./elc.sh examples/langtest -o "$RUN/elmods/langtest.elmod" >/dev/null

(sleep 22; echo stop) | timeout 90 ./eloader.sh --run-dir "$RUN" > "$RUN/run.log" 2>&1 || {
  echo "服务器退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  exit 1
}

check() {
  if grep -Fq -- "$1" "$RUN/run.log"; then
    echo "ok: $1"
  else
    echo "FAIL: 日志里没有找到: $1"
    tail -60 "$RUN/run.log"
    exit 1
  fi
}

check "钩子代理已经挂上 JVM"
check "正在启动模组 com.eloader.example.hello"
check "入口子程序被 E-Loader 调用了"
check "已改写类 net.minecraft.server.MinecraftServer"
check "[语言自测] 阶乘 5 = 120"
check "[语言自测] 1 加到 10 = 55"
check "[语言自测] 拼接测试 = abc-3"
check "[语言自测] 循环判断 结束时 全局计数器 = 10"
check "[语言自测] 逻辑运算 且 正常"
check "[语言自测] 逻辑运算 或 正常"
check "[语言自测] 逻辑运算 非 正常"
check "[语言自测] 数组成员数 = 3"
check "[语言自测] 列表成员 2 = 乙"
check "[语言自测] 列表成员 2 改了 = 乙改"
check "[语言自测] 取第一个 = 甲"
check "[语言自测] 数字列表累加 = 55"
check "[语言自测] 清除后数组成员数 = 0"
check "Done ("
check "服务器已经跑了 100 个刻"
check "stopServer 上的钩子真的响了"

MARKER="$RUN/elmods-data/com_eloader_example_hello/启动过.txt"
if [ -f "$MARKER" ] && grep -Fq "入口子程序在服务器启动之前跑过了" "$MARKER"; then
  echo "ok: 模组数据文件已写入"
else
  echo "FAIL: 模组数据文件不存在或内容不对: $MARKER"
  exit 1
fi

echo "冒烟测试通过"
