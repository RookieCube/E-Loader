#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ ! -f "${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}" ]; then
  echo "找不到 Minecraft 26.2 服务端 jar" >&2
  exit 2
fi

check() {
  if grep -Fq -- "$1" "$2"; then echo "ok: $1"; else echo "FAIL: 日志里没有找到: $1"; tail -60 "$2"; exit 1; fi
}

./build.sh
RUN="$ROOT/.work/deps-smoke-test"
rm -rf "$RUN"
mkdir -p "$RUN/elmods"
printf 'eula=true\n' > "$RUN/eula.txt"
./elc.sh examples/hello -o "$RUN/elmods/hello.elmod" >/dev/null

SRC="$ROOT/.work/dep-missing-src"
rm -rf "$SRC"
cp -r examples/hello "$SRC"
python3 - "$SRC/模组资料.ini" <<'PY'
import sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
s = s.replace("模组编号=com.eloader.example.hello", "模组编号=com.eloader.example.depmissing")
s = s.replace("需要的游戏版本=26.2", "需要的游戏版本=26.2\n依赖的模组编号=com.eloader.example.notexist")
open(p, "w", encoding="utf-8").write(s)
PY
./elc.sh "$SRC" -o "$RUN/elmods/depmissing.elmod" >/dev/null

(sleep 16; echo stop) | timeout 90 ./eloader.sh --run-dir "$RUN" > "$RUN/run.log" 2>&1 || {
  echo "服务端退出码异常，最后 40 行日志："
  tail -40 "$RUN/run.log"
  exit 1
}
check "跳过 depmissing.elmod: 缺少依赖 com.eloader.example.notexist" "$RUN/run.log"
check "正在启动模组 com.eloader.example.hello" "$RUN/run.log"
check "Done (" "$RUN/run.log"
check "模组加载阶段结束，成功 1 个" "$RUN/run.log"
echo "模组依赖冒烟测试通过"
