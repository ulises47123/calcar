#!/usr/bin/env bash
# Instala el APK de depuración en el celular conectado por adb y lo abre
set -euo pipefail
source "$(dirname "$0")/env.sh"; cd "$RAIZ"
adb install -r app/build/outputs/apk/debug/Calcar-debug.apk
adb shell monkey -p com.calcar.app -c android.intent.category.LAUNCHER 1
