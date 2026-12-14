#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUTPUT="${1:?Usage: build-termux-bridge.sh OUTPUT.jar}"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
ANDROID_JAR="${ANDROID_JAR:-}"
AIDL="${AIDL:-}"
D8="${D8:-}"

if [[ -n "$SDK" ]]; then
    shopt -s nullglob
    if [[ -z "$ANDROID_JAR" ]]; then
        platforms=("$SDK"/platforms/android-*/android.jar)
        if ((${#platforms[@]})); then
            ANDROID_JAR="$(printf '%s\n' "${platforms[@]}" | sort -V | tail -n 1)"
        fi
    fi
    build_tools=("$SDK"/build-tools/*)
    if ((${#build_tools[@]})); then
        latest_tools="$(printf '%s\n' "${build_tools[@]}" | sort -V | tail -n 1)"
        [[ -x "$latest_tools/aidl" ]] && AIDL="${AIDL:-$latest_tools/aidl}"
        [[ -x "$latest_tools/d8" ]] && D8="${D8:-$latest_tools/d8}"
    fi
fi

ANDROID_JAR="${ANDROID_JAR:-${PREFIX:-/data/data/com.termux/files/usr}/share/java/android.jar}"
AIDL="${AIDL:-aidl}"
D8="${D8:-d8}"
JAVAC="${JAVAC:-${JAVA_HOME:+$JAVA_HOME/bin/}javac}"

if [[ ! -r "$ANDROID_JAR" ]]; then
    echo "Android platform jar not found; set ANDROID_HOME or ANDROID_JAR" >&2
    exit 1
fi
for tool in "$AIDL" "$JAVAC" "$D8"; do
    if ! command -v "$tool" >/dev/null; then
        echo "Bridge build tool not found: $tool" >&2
        exit 1
    fi
done

mkdir -p "$(dirname "$OUTPUT")"
work_dir="$(mktemp -d "$(dirname "$OUTPUT")/.anland-bridge.XXXXXXXX")"
trap 'rm -r -- "$work_dir"' EXIT
source_dir="$ROOT_DIR/app/src/main"
mkdir -p "$work_dir/classes" "$work_dir/generated"
"$AIDL" -I"$source_dir/aidl" -o"$work_dir/generated" "$source_dir/aidl/com/anland/termux/ICompatibleBridge.aidl"
"$JAVAC" -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR" \
    -d "$work_dir/classes" \
    "$work_dir/generated/com/anland/termux/ICompatibleBridge.java" \
    "$source_dir/java/com/anland/termux/CompatibleBridge.java" \
    "$ROOT_DIR/termux/anland/AnlandBridge.java"
mapfile -d '' -t classes < <(find "$work_dir/classes" -name '*.class' -print0)
"$D8" --min-api 30 --lib "$ANDROID_JAR" --output "$work_dir/bridge.jar" "${classes[@]}"
chmod 0444 "$work_dir/bridge.jar"
mv -T -- "$work_dir/bridge.jar" "$OUTPUT"
