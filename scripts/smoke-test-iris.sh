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
    nohup Xvfb "$DISPLAY_NAME" -screen 0 1280x720x24 -ac +extension GLX +render -noreset >/dev/null 2>&1 &
    sleep 2
  fi
fi
command -v xdotool >/dev/null 2>&1 || { echo "需要 xdotool" >&2; exit 2; }

check() {
  if grep -Fq -- "$1" "$2"; then echo "ok: $1"; else echo "FAIL: 日志里没有找到: $1"; tail -60 "$2"; exit 1; fi
}

./build.sh
RUN="$ROOT/.work/iris-client-smoke"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
./elc.sh examples/sodium -o "$RUN/elmods/sodium.elmod" >/dev/null
./elc.sh examples/iris -o "$RUN/elmods/iris.elmod" >/dev/null

wait_log() {
  for i in $(seq 1 160); do
    if grep -Fq -- "$1" "$RUN/run.log" 2>/dev/null; then return 0; fi
    sleep 0.5
  done
  echo "等待日志超时: $1" >&2
  return 1
}
shot() {
  ffmpeg -loglevel error -f x11grab -video_size 1280x720 -i "$DISPLAY_NAME" -frames:v 1 -y "$RUN/$1" >/dev/null 2>&1 || true
}

(
  sleep 12
  for i in $(seq 1 30); do
    WID=$(DISPLAY="$DISPLAY_NAME" xdotool search --onlyvisible --name "Minecraft" 2>/dev/null | head -1 || true)
    if [ -n "${WID:-}" ]; then
      DISPLAY="$DISPLAY_NAME" xdotool windowfocus "$WID" 2>/dev/null || true
      break
    fi
    sleep 1
  done
  sleep 4
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers F8 2>/dev/null || true
  wait_log "性能模式 = 开"
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers F7 2>/dev/null || true
  wait_log "着色器效果 = 开"
  wait_log "着色器已绘制"
  sleep 1.5
  shot iris-on.png
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers F9 2>/dev/null || true
) &
SENDER=$!

if ! ELOADER_DISPLAY="$DISPLAY_NAME" timeout 240 ./eloader.sh --run-dir "$RUN" --client > "$RUN/run.log" 2>&1; then
  echo "客户端退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  kill "$SENDER" 2>/dev/null || true
  exit 1
fi
kill "$SENDER" 2>/dev/null || true
check "正在启动模组 com.eloader.example.iris" "$RUN/run.log"
check "已加载模组个数 = 2，sodium 是否存在 = 真" "$RUN/run.log"
check "正在启动模组 com.eloader.example.sodium" "$RUN/run.log"
check "性能模式 = 开（跳过界面背景渲染）" "$RUN/run.log"
check "着色器效果 = 开；检测到 Sodium 简易移植：是" "$RUN/run.log"
check "着色器已绘制：" "$RUN/run.log"
check "Stopping!" "$RUN/run.log"
if grep -Fq "钩子回调炸了" "$RUN/run.log"; then echo "FAIL: 钩子回调抛了异常"; grep -n "钩子回调炸了" "$RUN/run.log" | head -3; exit 1; else echo "ok: 没有钩子回调异常"; fi
[ -s "$RUN/iris-on.png" ] && echo "ok: 截图 iris-on.png" || { echo "FAIL: 缺截图 iris-on.png"; exit 1; }
SN=$(grep -n "正在启动模组 com.eloader.example.sodium" "$RUN/run.log" | head -1 | cut -d: -f1 || true)
IR=$(grep -n "正在启动模组 com.eloader.example.iris" "$RUN/run.log" | head -1 | cut -d: -f1 || true)
if [ -n "${SN:-}" ] && [ -n "${IR:-}" ] && [ "$SN" -lt "$IR" ]; then echo "ok: 依赖顺序 sodium 先于 iris（$SN < $IR）"; else echo "FAIL: 加载顺序不对（sodium=$SN iris=$IR）"; exit 1; fi
echo "Iris 简易移植冒烟测试通过"