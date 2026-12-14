#!/usr/bin/env bash
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]] || {
  echo 'Build the legacy fixture only on a disposable GitHub-hosted runner.' >&2
  exit 1
}

commit=791bd2b05750418a74c36313ae7dcbfad18b9283
fixture="$PWD/scripts/upgrade"
work=$(mktemp -d "${RUNNER_TEMP:?}/aureus-legacy.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
printf 'Aureus v2.5.6 debug baseline: %s\n' "$commit"
git archive "$commit" -- android src public capacitor.config.ts index.html package.json package-lock.json \
  postcss.config.js tailwind.config.ts tsconfig.json tsconfig.app.json tsconfig.node.json vite.config.ts | tar -x -C "$work"
cd "$work"

# Keep the app unchanged. Only the separately installed instrumentation APK gets the fixture.
tests=android/app/src/androidTest
mkdir -p "$tests/assets"
node "$fixture/fixture.mjs" --asset > "$tests/assets/legacy-storage.json"
cp "$fixture/LegacyStorageTest.java" "$tests/java/com/aureus/moneytracking/"
npm ci --ignore-scripts --no-fund
./node_modules/.bin/vite build
./node_modules/.bin/cap sync android
cd android
bash gradlew --no-daemon -PAUREUS_VERSION_NAME=2.5.6 -PAUREUS_VERSION_CODE=2005006 \
  :app:assembleDebug :app:assembleDebugAndroidTest
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk "$RUNNER_TEMP/legacy-test.apk"
cp app/build/outputs/apk/debug/app-debug.apk "$RUNNER_TEMP/legacy.apk"
