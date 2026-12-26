#!/usr/bin/env bash
set -euo pipefail

TAG="${1:-}"
if [[ ! "$TAG" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-(alpha|beta|rc)\.[0-9]+)?$ ]]; then
  echo "Unsupported release tag: $TAG" >&2
  exit 2
fi

SOURCE_JAR="build/libs/pheads-$TAG.jar"
TARGET_JAR="build/release/pheads-$TAG.jar"
if [[ ! -f "$SOURCE_JAR" ]]; then
  echo "Expected build output not found: $SOURCE_JAR" >&2
  exit 1
fi

PLUGIN_YML="$(unzip -p "$SOURCE_JAR" plugin.yml)"
if ! grep -Fxq "version: '$TAG'" <<<"$PLUGIN_YML"; then
  echo "Built plugin.yml does not report release version $TAG" >&2
  echo "$PLUGIN_YML" >&2
  exit 1
fi

mkdir -p build/release
cp "$SOURCE_JAR" "$TARGET_JAR"
cd build/release
sha256sum "pheads-$TAG.jar" > "pheads-$TAG.jar.sha256"
sha256sum --check "pheads-$TAG.jar.sha256"
