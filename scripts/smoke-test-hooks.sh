#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ ! -f "${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}" ]; then
  echo "找不到 Minecraft 26.2 服务端 jar。请设置 ELOADER_MC_SERVER_JAR 或把它放到 .work/mc262/server.jar" >&2
  exit 2
fi

./build.sh
RUN="$ROOT/.work/hooks-smoke-test"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
printf 'eula=true\n' > "$RUN/eula.txt"
./elc.sh examples/hooktest -o "$RUN/elmods/hooktest.elmod" >/dev/null

(sleep 20; echo stop) | timeout 90 ./eloader.sh --run-dir "$RUN" > "$RUN/run.log" 2>&1 || {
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
check "正在启动模组 com.eloader.example.hooktest"
check "位置 = head，参数个数 = 1，宿主 = "
check "net.minecraft.server.dedicated.DedicatedServer"
check "参数 1 = "
check "getServerModName 在 head 被取消调用，已取消 = 真"
check "取服务器模组名 = ELoader-取消版"
check "getServerVersion 原返回值 = "
check "位置 = tail"
check "取服务器版本 = ELoader-26.2-测试版"
echo "钩子上下文冒烟测试通过"