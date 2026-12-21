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
RUN="$ROOT/.work/jei-client-smoke"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
./elc.sh examples/jei -o "$RUN/elmods/jei.elmod" >/dev/null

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
  sleep 2
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers j 2>/dev/null || true
  wait_log "查询面板已绘制"
  sleep 1.5
  shot shot-page1.png
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers Right 2>/dev/null || true
  wait_log "翻到第 2 页"
  sleep 1.5
  shot shot-page2.png
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers k 2>/dev/null || true
  wait_log "选中物品"
  sleep 1.5
  shot shot-selected.png
  DISPLAY="$DISPLAY_NAME" xdotool type --clearmodifiers --delay 80 "tie" 2>/dev/null || true
  wait_log "搜索词 = tie，匹配 1 项"
  sleep 1.5
  shot shot-search-tie.png
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers BackSpace BackSpace BackSpace 2>/dev/null || true
  wait_log "搜索词 = （空），匹配 8 项"
  sleep 1.2
  shot shot-search-empty.png
  DISPLAY="$DISPLAY_NAME" xdotool key --clearmodifiers j 2>/dev/null || true
) &
SENDER=$!

if ! ELOADER_DISPLAY="$DISPLAY_NAME" timeout 240 ./eloader.sh --run-dir "$RUN" --client > "$RUN/run.log" 2>&1; then
  echo "客户端退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  kill "$SENDER" 2>/dev/null || true
  exit 1
fi
kill "$SENDER" 2>/dev/null || true
check "正在启动模组 com.eloader.example.jei" "$RUN/run.log"
check "查询面板已打开；物品 8 项，共 3 页" "$RUN/run.log"
check "查询面板已绘制：物品 8 项" "$RUN/run.log"
check "翻到第 2 页" "$RUN/run.log"
check "选中物品：铁锭（配方：铁矿石烧制（示例配方））" "$RUN/run.log"
check "搜索词 = tie，匹配 1 项" "$RUN/run.log"
check "搜索词 = （空），匹配 8 项" "$RUN/run.log"
check "查询面板已关闭，示例结束，停客户端" "$RUN/run.log"
check "Stopping!" "$RUN/run.log"
if grep -Fq "钩子回调炸了" "$RUN/run.log"; then echo "FAIL: 钩子回调抛了异常"; grep -n "钩子回调炸了" "$RUN/run.log" | head -3; exit 1; else echo "ok: 没有钩子回调异常"; fi
for f in shot-page1.png shot-page2.png shot-selected.png shot-search-tie.png shot-search-empty.png; do [ -s "$RUN/$f" ] && echo "ok: 截图 $f" || { echo "FAIL: 缺截图 $f"; exit 1; }; done
echo "JEI 简易移植冒烟测试通过（翻页 / 选中 / 搜索）"