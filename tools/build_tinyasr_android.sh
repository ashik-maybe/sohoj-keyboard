#!/usr/bin/env bash
set -euo pipefail

# Builds tinyasr (Rust staticlib, C API) and the JNI bridge for Android ABIs.
# Requires: Android NDK (ANDROID_NDK_HOME), Rust toolchain with Android targets.
# Output: app/build/generated/jniLibs/<abi>/libtinyasr_jni.so

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TINYASR_DIR="$ROOT_DIR/third_party/tinyasr"
JNI_DIR="$ROOT_DIR/app/src/main/jni"
OUT_ROOT="$ROOT_DIR/app/build/generated/jniLibs"
BUILD_ROOT="$ROOT_DIR/app/build/tinyasr"

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME is required}"
: "${ANDROID_API:=21}"

HOST_TAG="linux-x86_64"
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$HOST_TAG"
if [ ! -d "$TOOLCHAIN" ]; then
  echo "NDK toolchain not found: $TOOLCHAIN" >&2
  exit 1
fi

ABIS=(armeabi-v7a arm64-v8a x86 x86_64)
TARGETS=(armv7-linux-androideabi aarch64-linux-android i686-linux-android x86_64-linux-android)
CLANGS=(armv7a-linux-androideabi${ANDROID_API}-clang aarch64-linux-android${ANDROID_API}-clang i686-linux-android${ANDROID_API}-clang x86_64-linux-android${ANDROID_API}-clang)

for i in "${!ABIS[@]}"; do
  ABI="${ABIS[$i]}"
  TARGET="${TARGETS[$i]}"
  CLANG="${CLANGS[$i]}"
  CC_BIN="$TOOLCHAIN/bin/$CLANG"
  AR_BIN="$TOOLCHAIN/bin/llvm-ar"

  echo "==> Building tinyasr for $ABI ($TARGET)"
  mkdir -p "$BUILD_ROOT/$ABI"

  TARGET_ENV="${TARGET//-/_}"
  export CC_${TARGET_ENV}="$CC_BIN"
  export AR_${TARGET_ENV}="$AR_BIN"
  export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$TOOLCHAIN/bin/armv7a-linux-androideabi${ANDROID_API}-clang"
  export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_RUSTFLAGS="-C target-feature=+neon,-fp16"
  export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$TOOLCHAIN/bin/aarch64-linux-android${ANDROID_API}-clang"
  export CARGO_TARGET_I686_LINUX_ANDROID_LINKER="$TOOLCHAIN/bin/i686-linux-android${ANDROID_API}-clang"
  export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$TOOLCHAIN/bin/x86_64-linux-android${ANDROID_API}-clang"

  cargo build \
    --manifest-path "$TINYASR_DIR/Cargo.toml" \
    --release \
    --target "$TARGET" \
    --no-default-features \
    --features std,c-api \
    --target-dir "$BUILD_ROOT/cargo"

  STATIC_LIB="$BUILD_ROOT/cargo/$TARGET/release/libtinyasr.a"
  if [ ! -f "$STATIC_LIB" ]; then
    echo "Missing static library: $STATIC_LIB" >&2
    exit 1
  fi

  mkdir -p "$OUT_ROOT/$ABI"
  if [ -f "$JNI_DIR/tinyasr_jni.c" ]; then
    echo "==> Building JNI bridge for $ABI"
    "$CC_BIN" \
      -shared -fPIC -O2 -Wall -Wextra \
      -I"$TINYASR_DIR/include" \
      -I"$JNI_DIR" \
      -o "$OUT_ROOT/$ABI/libtinyasr_jni.so" \
      "$JNI_DIR/tinyasr_jni.c" \
      -Wl,--whole-archive "$STATIC_LIB" -Wl,--no-whole-archive \
      -llog -lm -ldl
  else
    echo "==> JNI source not present, skipping shared library for $ABI"
  fi
done

echo "TinyASR Android build complete."
