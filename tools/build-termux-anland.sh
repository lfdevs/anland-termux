#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="$ROOT_DIR/out"
SRC_DIR="$ROOT_DIR/termux/anland"

is_termux() {
  [[ "${PREFIX:-}" == /data/data/com.termux/files/usr ]] ||
    [[ -d /data/data/com.termux/files/usr && "$(uname -o 2>/dev/null || true)" == Android ]]
}

resolve_ndk_clang() {
  local default_clang="aarch64-linux-android21-clang"
  local ndk_clang="${ANDROID_NDK_HOME:-}/toolchains/llvm/prebuilt/linux-x86_64/bin/$default_clang"

  if [[ -n "${CC:-}" ]]; then
    printf '%s\n' "$CC"
  elif command -v "$default_clang" >/dev/null 2>&1; then
    command -v "$default_clang"
  elif [[ -n "${ANDROID_NDK_HOME:-}" && -x "$ndk_clang" ]]; then
    printf '%s\n' "$ndk_clang"
  else
    return 1
  fi
}

if ! is_termux; then
  CC="$(resolve_ndk_clang)" || {
    echo "NDK clang not found: aarch64-linux-android21-clang" >&2
    echo "Set ANDROID_NDK_HOME or put the compiler on PATH." >&2
    exit 1
  }
  export CC
fi

mkdir -p "$OUT_DIR"
build_dir="$(mktemp -d "$OUT_DIR/.anland-build.XXXXXXXX")"
trap 'rm -r -- "$build_dir"' EXIT
make -C "$SRC_DIR" BUILD_DIR="$build_dir" all bridge
install -m 0700 "$build_dir/anland" "$OUT_DIR/anland"
install -m 0444 "$build_dir/anland-bridge.jar" "$OUT_DIR/anland-bridge.jar"
printf 'Built %s\n' "$OUT_DIR/anland" "$OUT_DIR/anland-bridge.jar"
