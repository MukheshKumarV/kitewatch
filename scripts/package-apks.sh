#!/usr/bin/env bash
# Builds release APKs for phone and watch and copies them into apk/ with versioned names
# and SHA-256 checksums, for people who want to install without building.
set -euo pipefail
cd "$(dirname "$0")/.."

./gradlew assembleRelease

version=$(grep -m1 'versionName' wear/build.gradle.kts | sed -E 's/.*"(.*)".*/\1/')
rm -f apk/*.apk apk/SHA256SUMS
cp mobile/build/outputs/apk/release/mobile-release.apk "apk/kitewatch-phone-v$version.apk"
cp wear/build/outputs/apk/release/wear-release.apk "apk/kitewatch-watch-v$version.apk"
(cd apk && shasum -a 256 *.apk > SHA256SUMS)
ls -lh apk
