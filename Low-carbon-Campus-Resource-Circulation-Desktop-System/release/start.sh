#!/usr/bin/env sh
set -e
cd "$(dirname "$0")"

# 优先使用 JAVA_HOME；否则使用 PATH 中的 java
JAVA_BIN=""
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  JAVA_BIN="$(command -v java || true)"
fi

if [ -z "$JAVA_BIN" ]; then
  echo "[ERROR] Java was not found."
  echo "Please install JDK/JRE 17 or newer: https://adoptium.net/"
  exit 1
fi

VERSION="$("$JAVA_BIN" -XshowSettings:properties -version 2>&1 \
  | awk -F'= *' '/java.specification.version/ {print $2; exit}')"
MAJOR="${VERSION%%.*}"

case "$MAJOR" in
  ''|*[!0-9]*)
    echo "[ERROR] Could not determine Java version: $JAVA_BIN"
    exit 1
    ;;
esac

if [ "$MAJOR" -lt 17 ]; then
  echo "[ERROR] Java 17 or newer is required (detected $VERSION)."
  echo "Current java: $JAVA_BIN"
  echo "Set JAVA_HOME to a JDK 17+ or put Java 17+ first in PATH."
  exit 1
fi

echo "Starting Campus Recycle (Resource Loop) ..."
echo "Using Java: $JAVA_BIN"
exec "$JAVA_BIN" -jar campus-recycle.jar "$@"
