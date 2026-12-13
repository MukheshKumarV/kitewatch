#!/usr/bin/env bash
# Re-renders the README screenshots from sample-data previews (no device needed) and
# copies them into docs/screenshots/. Phone shots are cropped to their content (needs python3 + Pillow).
set -euo pipefail
cd "$(dirname "$0")/.."

./gradlew :wear:updateDebugScreenshotTest :mobile:updateDebugScreenshotTest

out=docs/screenshots
wear=wear/src/screenshotTestDebug/reference/com/mukheshv/kitewatch/wear/WearScreenshotsKt
phone=mobile/src/screenshotTestDebug/reference/com/mukheshv/kitewatch/mobile/PhoneScreenshotsKt

for name in GreenDay RedDay PreOpen Holdings; do
  cp "$wear"/Watch${name}_*.png "$out/watch-$(echo "$name" | sed -E 's/([a-z])([A-Z])/\1-\2/g' | tr '[:upper:]' '[:lower:]').png"
done
for name in Setup LoginNeeded Connected; do
  dest="$out/phone-$(echo "$name" | sed -E 's/([a-z])([A-Z])/\1-\2/g' | tr '[:upper:]' '[:lower:]').png"
  cp "$phone"/Phone${name}_*.png "$dest"
  python3 -c 'import sys; from PIL import Image; p = sys.argv[1]; Image.open(p).crop((0, 0, 1080, 1500)).resize((540, 750), Image.LANCZOS).save(p)' "$dest"
done
ls -1 "$out"
