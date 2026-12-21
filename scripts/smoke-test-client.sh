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
  if ! command -v Xvfb >/dev/null 2>&1; then
    echo "显示 $DISPLAY_NAME 不可用，也没有 Xvfb。请用 ELOADER_DISPLAY 指向一个可用的 X 显示。" >&2
    exit 2
  fi
  echo "显示 $DISPLAY_NAME 没人用，自己起一个 Xvfb 1280x720"
  nohup Xvfb "$DISPLAY_NAME" -screen 0 1280x720x24 -ac +extension GLX +render -noreset >/dev/null 2>&1 &
  sleep 2
fi

./build.sh
RUN="$ROOT/.work/client-smoke-test"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
./elc.sh examples/clienthello -o "$RUN/elmods/clienthello.elmod" >/dev/null

if ! ELOADER_DISPLAY="$DISPLAY_NAME" timeout 240 ./eloader.sh --run-dir "$RUN" --client > "$RUN/run.log" 2>&1; then
  echo "客户端退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  exit 1
fi

check() {
  if grep -Fq -- "$1" "$RUN/run.log"; then
    echo "ok: $1"
  else
    echo "FAIL: 日志里没有找到: $1"
    tail -60 "$RUN/run.log"
    exit 1
  fi
}

check "正在启动模组 com.eloader.example.clienthello"
check "入口子程序被 E-Loader 调用了"
check "已改写类 net.minecraft.client.Minecraft"
check "客户端已经算了 100 个刻"
check "客户端已经算了 200 个刻"
check "客户端已经算了 300 个刻"
check "现在让客户端自己停下来"
check "stop 上的钩子真的响了"
check "Stopping!"
echo "客户端冒烟测试通过（显示 $DISPLAY_NAME）"
