#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

CLIENT_DIR="${ELOADER_MC_CLIENT_DIR:-$ROOT/.work/mc262/client}"
if [ ! -f "$CLIENT_DIR/client.jar" ] || [ ! -d "$CLIENT_DIR/assets" ]; then
  echo "缺少客户端文件（$CLIENT_DIR）。先运行: python3 scripts/fetch_client.py" >&2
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
if ! command -v xdotool >/dev/null 2>&1; then
  echo "需要 xdotool 来向 Xvfb 发送键鼠事件" >&2
  exit 2
fi

check() {
  if grep -Fq -- "$1" "$2"; then
    echo "ok: $1"
  else
    echo "FAIL: 日志里没有找到: $1"
    tail -60 "$2"
    exit 1
  fi
}

./build.sh
RUN="$ROOT/.work/keys-client-smoke"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
./elc.sh examples/keytest -o "$RUN/elmods/keytest.elmod" >/dev/null

(
  sleep 12
  for i in 1 2 3 4 5 6 7 8 9 10 11 12; do
    WID=$(DISPLAY="$DISPLAY_NAME" xdotool search --onlyvisible --name "Minecraft" 2>/dev/null | head -1 || true)
    if [ -n "${WID:-}" ]; then
      DISPLAY="$DISPLAY_NAME" xdotool windowfocus "$WID" 2>/dev/null || true
      DISPLAY="$DISPLAY_NAME" xdotool mousemove --window "$WID" 100 100 click 1 2>/dev/null || true
      sleep 0.3
      DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers a 2>/dev/null || true
      sleep 0.3
      DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers b 2>/dev/null || true
    fi
    sleep 3
  done
) &
SENDER=$!

if ! ELOADER_DISPLAY="$DISPLAY_NAME" timeout 240 ./eloader.sh --run-dir "$RUN" --client > "$RUN/run.log" 2>&1; then
  echo "客户端退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  kill "$SENDER" 2>/dev/null || true
  exit 1
fi
kill "$SENDER" 2>/dev/null || true
check "正在启动模组 com.eloader.example.keytest" "$RUN/run.log"
check "注册表：个数 = 2，问候 = 你好，键 2 = 第二项" "$RUN/run.log"
check "界面打开事件：" "$RUN/run.log"
check "参数个数 = 2" "$RUN/run.log"
check "按键事件：键码 = 65" "$RUN/run.log"
check "鼠标事件：按键 = 0" "$RUN/run.log"
check "按键绑定 B 触发，键码 = 66" "$RUN/run.log"
check "Stopping!" "$RUN/run.log"
echo "键鼠/按键绑定/注册表冒烟测试通过"
