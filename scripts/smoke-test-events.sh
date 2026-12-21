#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ ! -f "${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}" ]; then
  echo "找不到 Minecraft 26.2 服务端 jar" >&2
  exit 2
fi

DISPLAY_NAME="${ELOADER_DISPLAY:-:11}"
if ! DISPLAY="$DISPLAY_NAME" xdpyinfo >/dev/null 2>&1; then
  if command -v Xvfb >/dev/null 2>&1; then
    echo "显示 $DISPLAY_NAME 没人用，自己起一个 Xvfb 1280x720"
    nohup Xvfb "$DISPLAY_NAME" -screen 0 1280x720x24 -ac +extension GLX +render -noreset >/dev/null 2>&1 &
    sleep 2
  fi
fi

./build.sh

check() {
  if grep -Fq -- "$1" "$2"; then
    echo "ok: $1"
  else
    echo "FAIL: 日志里没有找到: $1"
    tail -60 "$2"
    exit 1
  fi
}

# ---- 服务端 ----
SRV="$ROOT/.work/events-server-smoke"
rm -rf "$SRV"
mkdir -p "$SRV/elmods"
printf 'eula=true\n' > "$SRV/eula.txt"
./elc.sh examples/eventtest -o "$SRV/elmods/eventtest.elmod" >/dev/null
(sleep 18; echo stop) | timeout 90 ./eloader.sh --run-dir "$SRV" > "$SRV/run.log" 2>&1 || {
  echo "服务端退出码异常"; tail -40 "$SRV/run.log"; exit 1
}
check "正在启动模组 com.eloader.example.eventtest" "$SRV/run.log"
check "资源内容 = 你好，这是模组资源。" "$SRV/run.log"
check "服务器刻事件第一次触发，当前刻 = " "$SRV/run.log"
check "服务器停止事件触发" "$SRV/run.log"

# ---- 客户端 ----
RUN="$ROOT/.work/events-client-smoke"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
./elc.sh examples/eventtest -o "$RUN/elmods/eventtest.elmod" >/dev/null
if ! ELOADER_DISPLAY="$DISPLAY_NAME" timeout 240 ./eloader.sh --run-dir "$RUN" --client > "$RUN/run.log" 2>&1; then
  echo "客户端退出码异常"; tail -40 "$RUN/run.log"; exit 1
fi
check "客户端刻事件第 100 次触发" "$RUN/run.log"
check "客户端刻事件第 200 次触发，准备停客户端" "$RUN/run.log"
check "界面渲染事件第 1 次触发" "$RUN/run.log"
check "客户端停止事件触发" "$RUN/run.log"
check "Stopping!" "$RUN/run.log"
echo "事件与资源冒烟测试通过"
