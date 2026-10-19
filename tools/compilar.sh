#!/usr/bin/env bash
# Compila el APK de depuración (o release con: tools/compilar.sh release)
set -euo pipefail
source "$(dirname "$0")/env.sh"; cd "$RAIZ"
SDK_WIN="$(cd "$ANDROID_HOME" && pwd -W)"
echo "sdk.dir=${SDK_WIN/:/\:}" > local.properties
TAREA=":app:assembleDebug"; [ "${1:-}" = release ] && TAREA=":app:assembleRelease"
./gradlew --console=plain "$TAREA"
find app/build/outputs/apk -name 'Calcar*.apk'
