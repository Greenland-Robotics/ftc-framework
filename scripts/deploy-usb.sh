#!/usr/bin/env bash
#
# Builds the robot app, installs it on the Control Hub plugged into this computer by USB, and
# starts it. The "Deploy to robot (USB)" task in VS Code runs this.
#
# The dev container can't see USB devices, so inside it this uses your computer's own adb
# (Android platform-tools), reached at host.docker.internal: install platform-tools on the
# computer once, plug in the Control Hub's USB-C port, and run `adb devices` there (or
# ./open-workspace, which starts it). Outside a container it just uses the local adb.
#
# Usage: scripts/deploy-usb.sh [--check]
#   --check  Only check that the Control Hub is found on USB; build and install nothing

set -euo pipefail

APK=robot/build/outputs/apk/debug/robot-debug.apk
APP=com.qualcomm.ftcrobotcontroller

die() { printf '\033[1;31mError:\033[0m %s\n' "$*" >&2; exit 1; }
info() { printf '\033[1;34m==>\033[0m %s\n' "$*" >&2; }

cd "$(dirname "${BASH_SOURCE[0]}")/.."

adb_cmd=(adb)
if [[ -f /.dockerenv || -n "${REMOTE_CONTAINERS:-}" ]] && getent hosts host.docker.internal > /dev/null; then
    adb_cmd=(adb -H host.docker.internal -P 5037)
    if ! "${adb_cmd[@]}" devices > /dev/null 2>&1; then
        die "Can't reach adb on your computer. In a terminal on your computer (not in VS Code), run:
    adb devices
If adb isn't installed there: brew install --cask android-platform-tools (macOS),
or install Android platform-tools from https://developer.android.com/tools/releases/platform-tools"
    fi
fi

# Only USB devices: a Wi-Fi connection (192.168.43.1:5555) has its own task
devices="$("${adb_cmd[@]}" devices | awk 'NR > 1 && $2 == "device" && $1 !~ /:/ { print $1 }')"
count="$(printf '%s' "$devices" | grep -c . || true)"
if [[ "$count" -eq 0 ]]; then
    "${adb_cmd[@]}" devices >&2
    die "No Control Hub on USB. Plug a USB-C data cable into the Control Hub's USB-C port.
If it shows as 'unauthorized' above, unplug and plug it back in; if it doesn't show at all, try another cable."
elif [[ "$count" -gt 1 ]]; then
    die "More than one device on USB ($(echo $devices)). Unplug all but the Control Hub."
fi

if [[ "${1:-}" == --check ]]; then
    info "Found the Control Hub on USB: $devices"
    exit 0
fi

info "Building the robot app"
./gradlew --console=plain :robot:assembleDebug

info "Installing on $devices"
"${adb_cmd[@]}" -s "$devices" install -r "$APK"

info "Starting the Robot Controller app"
"${adb_cmd[@]}" -s "$devices" shell monkey -p "$APP" -c android.intent.category.LAUNCHER 1 > /dev/null
info "Deployed."
