#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SERVER_JAR="${ELOADER_MC_SERVER_JAR:-$ROOT/.work/mc262/server.jar}"
SERVER_CACHE="${ELOADER_MC_CACHE:-$ROOT/.work/mc262/ex}"
CLIENT_DIR="${ELOADER_MC_CLIENT_DIR:-$ROOT/.work/mc262/client}"
MODE="server"
RUN_DIR=""
GAME_MAIN=""
GAME_ARGS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --run-dir) RUN_DIR="$2"; shift 2;;
    --game-main) GAME_MAIN="$2"; shift 2;;
    --client) MODE="client"; shift;;
    --server) MODE="server"; shift;;
    --) shift; GAME_ARGS=("$@"); break;;
    *) echo "不认识的参数: $1" >&2; exit 2;;
  esac
done
if [ -z "$RUN_DIR" ]; then echo "用法: ./eloader.sh --run-dir <运行目录> [--server|--client] [-- <游戏参数...>]" >&2; exit 2; fi
RUN_DIR="$(cd "$RUN_DIR" && pwd)"
if [ ! -f "$ROOT/dist/eloader.jar" ]; then echo "还没构建，先运行 ./build.sh" >&2; exit 2; fi
JAVA_BIN="${ELOADER_MC_JAVA:-}"
if [ -z "$JAVA_BIN" ]; then
  for c in "$ROOT/.work/jdk25/bin/java" /usr/lib/jvm/java-25-openjdk/bin/java /usr/lib/jvm/java-25-openjdk-amd64/bin/java; do
    if [ -x "$c" ]; then JAVA_BIN="$c"; break; fi
  done
fi
if [ -z "$JAVA_BIN" ]; then JAVA_BIN="$(command -v java || true)"; fi
if [ -z "$JAVA_BIN" ]; then echo "找不到 Java 25，请用 ELOADER_MC_JAVA 指定。" >&2; exit 2; fi
AGENT="$ROOT/dist/eloader.jar"
mkdir -p "$RUN_DIR/elmods"

if [ "$MODE" = "client" ]; then
  if [ ! -f "$CLIENT_DIR/client.jar" ]; then
    echo "找不到客户端文件: $CLIENT_DIR/client.jar。先运行 python3 scripts/fetch_client.py" >&2
    exit 2
  fi
  if [ ! -d "$CLIENT_DIR/assets" ]; then
    echo "找不到客户端资源: $CLIENT_DIR/assets。先运行 python3 scripts/fetch_client.py" >&2
    exit 2
  fi
  CP="$ROOT/dist/eloader.jar:$CLIENT_DIR/client.jar"
  while IFS= read -r j; do CP="$CP:$j"; done < <(find "$CLIENT_DIR/libraries" -name '*.jar' | sort)
  export DISPLAY="${ELOADER_DISPLAY:-:11}"
  export LIBGL_ALWAYS_SOFTWARE="${LIBGL_ALWAYS_SOFTWARE:-1}"
  cd "$RUN_DIR"
  exec "$JAVA_BIN" -Xmx2G \
    --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED \
    -Djava.library.path="$CLIENT_DIR/natives/java" \
    -Dorg.lwjgl.system.SharedLibraryExtractPath="$CLIENT_DIR/natives/lwjgl" \
    -Djna.tmpdir="$CLIENT_DIR/natives/jna" \
    -Dio.netty.native.workdir="$CLIENT_DIR/natives/netty" \
    -Dminecraft.launcher.brand=eloader -Dminecraft.launcher.version=0.1.0 \
    -javaagent:"$AGENT" -cp "$CP" com.eloader.core.ELoaderBootstrap \
    --run-dir "$RUN_DIR" --game-main "${GAME_MAIN:-net.minecraft.client.main.Main}" -- \
    --username Dev --version 26.2 --gameDir "$RUN_DIR" --assetsDir "$CLIENT_DIR/assets" --assetIndex 32 \
    --uuid 00000000000000000000000000000000 --accessToken 0 --clientId 0 --xuid 0 --versionType release \
    --width 1280 --height 720 ${GAME_ARGS[@]+"${GAME_ARGS[@]}"}
fi

if [ ! -f "$SERVER_JAR" ]; then echo "找不到 Minecraft 26.2 服务端 jar: $SERVER_JAR（可用 ELOADER_MC_SERVER_JAR 指定）" >&2; exit 2; fi
if [ ! -f "$SERVER_CACHE/META-INF/versions/26.2/server-26.2.jar" ]; then
  echo "[E-Loader] 第一次运行，正在解压服务端 jar 到 $SERVER_CACHE" >&2
  mkdir -p "$SERVER_CACHE"
  (cd "$SERVER_CACHE" && unzip -qo "$SERVER_JAR")
fi
CP="$ROOT/dist/eloader.jar"
while IFS= read -r j; do CP="$CP:$j"; done < <(find "$SERVER_CACHE/META-INF/libraries" -name '*.jar' | sort)
CP="$CP:$SERVER_CACHE/META-INF/versions/26.2/server-26.2.jar"
cd "$RUN_DIR"
if [ -n "$GAME_MAIN" ]; then
  exec "$JAVA_BIN" -Xmx2G -javaagent:"$AGENT" -cp "$CP" com.eloader.core.ELoaderBootstrap --run-dir "$RUN_DIR" --game-main "$GAME_MAIN" -- ${GAME_ARGS[@]+"${GAME_ARGS[@]}"}
else
  exec "$JAVA_BIN" -Xmx2G -javaagent:"$AGENT" -cp "$CP" com.eloader.core.ELoaderBootstrap --run-dir "$RUN_DIR" -- ${GAME_ARGS[@]+"${GAME_ARGS[@]}"}
fi
