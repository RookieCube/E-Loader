#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
JAVA_BIN="${ELOADER_ELC_JAVA:-java}"
exec "$JAVA_BIN" -cp "$PWD/dist/eloader.jar" com.eloader.epl.EplCompilerCli "$@"
