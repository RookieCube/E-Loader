#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
ROOT="$PWD"
mkdir -p libs build/classes dist
if [ ! -f libs/asm-9.8.jar ]; then
  curl -fsSL --max-time 120 -o libs/asm-9.8.jar https://repo1.maven.org/maven2/org/ow2/asm/asm/9.8/asm-9.8.jar
fi
JAVAC_BIN="${JAVAC:-javac}"
JAR_BIN="${JAR:-jar}"
rm -rf build/classes && mkdir -p build/classes
mapfile -t SOURCES < <(find src -name '*.java' | sort)
"$JAVAC_BIN" -encoding UTF-8 --release 17 -cp libs/asm-9.8.jar -d build/classes "${SOURCES[@]}"
(cd build/classes && "$JAR_BIN" xf "$ROOT/libs/asm-9.8.jar")
cat > build/MANIFEST.MF <<EOF
Manifest-Version: 1.0
Premain-Class: com.eloader.agent.ELoaderAgent
Main-Class: com.eloader.core.ELoaderBootstrap
EOF
"$JAR_BIN" cfm dist/eloader.jar build/MANIFEST.MF -C build/classes .
echo "构建完成: dist/eloader.jar"
