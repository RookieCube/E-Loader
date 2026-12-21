#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SERVER_JAR="${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}"
CACHE_DIR="${ELOADER_MC_CACHE:-$ROOT/.work/mc262/ex}"
JAVA_BIN="${ELOADER_MC_JAVA:-}"
if [ -z "$JAVA_BIN" ]; then
  for c in "$ROOT/.work/jdk25/bin/java" /usr/lib/jvm/java-25-openjdk/bin/java /usr/lib/jvm/java-25-openjdk-amd64/bin/java; do
    if [ -x "$c" ]; then JAVA_BIN="$c"; break; fi
  done
fi
if [ -z "$JAVA_BIN" ]; then JAVA_BIN="$(command -v java || true)"; fi
if [ -z "$JAVA_BIN" ]; then echo "找不到 Java 25，请用 ELOADER_MC_JAVA 指定。" >&2; exit 2; fi
RUN_DIR=""
GAME_MAIN=""
GAME_ARGS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --run-dir) RUN_DIR="$2"; shift 2;;
    --game-main) GAME_MAIN="$2"; shift 2;;
    --) shift; GAME_ARGS=("$@"); break;;
    *) echo "不认识的参数: $1" >&2; exit 2;;
  esac
done
if [ -z "$RUN_DIR" ]; then echo "用法: ./eloader.sh --run-dir <服务器运行目录> [-- <游戏参数...>]" >&2; exit 2; fi
RUN_DIR="$(cd "$RUN_DIR" && pwd)"
if [ ! -f "$SERVER_JAR" ]; then echo "找不到 Minecraft 26.2 服务端 jar: $SERVER_JAR（可用 ELOADER_MC_SERVER_JAR 指定）" >&2; exit 2; fi
if [ ! -f "$ROOT/dist/eloader.jar" ]; then echo "还没构建，先运行 ./build.sh" >&2; exit 2; fi
if [ ! -f "$CACHE_DIR/META-INF/versions/26.2/server-26.2.jar" ]; then
  echo "[E-Loader] 第一次运行，正在解压服务端 jar 到 $CACHE_DIR" >&2
  mkdir -p "$CACHE_DIR"
  (cd "$CACHE_DIR" && unzip -qo "$SERVER_JAR")
fi
CP="$ROOT/dist/eloader.jar"
while IFS= read -r j; do CP="$CP:$j"; done < <(find "$CACHE_DIR/META-INF/libraries" -name '*.jar' | sort)
CP="$CP:$CACHE_DIR/META-INF/versions/26.2/server-26.2.jar"
mkdir -p "$RUN_DIR/elmods"
cd "$RUN_DIR"
AGENT="$ROOT/dist/eloader.jar"
if [ -n "$GAME_MAIN" ]; then
  exec "$JAVA_BIN" -Xmx2G -javaagent:"$AGENT" -cp "$CP" com.eloader.core.ELoaderBootstrap --run-dir "$RUN_DIR" --game-main "$GAME_MAIN" -- ${GAME_ARGS[@]+"${GAME_ARGS[@]}"}
else
  exec "$JAVA_BIN" -Xmx2G -javaagent:"$AGENT" -cp "$CP" com.eloader.core.ELoaderBootstrap --run-dir "$RUN_DIR" -- ${GAME_ARGS[@]+"${GAME_ARGS[@]}"}
fi
