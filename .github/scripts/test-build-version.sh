#!/usr/bin/env bash
set -euo pipefail

BASE_VERSION="$(./gradlew -q properties --no-daemon -Ppaper.api.full-version=26.4.1.build.90-beta | sed -n 's/^version: //p' | head -n 1)"
VERSIONS=(
  "$BASE_VERSION-alpha.1"
  "$BASE_VERSION-beta.1"
  "$BASE_VERSION-rc.1"
  "$BASE_VERSION"
)

for release_version in "${VERSIONS[@]}"; do
  ./gradlew clean jar --no-daemon -Ppaper.api.full-version=26.4.1.build.90-beta -PreleaseVersion="$release_version" >/dev/null

  bash .github/scripts/package-release.sh "$release_version"
  test -f "build/release/pheads-$release_version.jar"
  test -f "build/release/pheads-$release_version.jar.sha256"
done

echo "Release build version regression tests passed."
