#!/usr/bin/env bash
# Build PanoLite on NixOS, where stock Android SDK binaries (aapt2, zipalign, ...)
# cannot run directly (generic ELF interpreter vs NixOS stub loader).
# Creates a patched SDK farm in /tmp/opencode/panolite-sdk and builds offline
# (--offline uses the already-cached Gradle/AGP/JUnit artifacts).
set -euo pipefail
cd "$(dirname "$0")/.."

REAL_SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT_VERSION="35.0.0"
FARM="${PANOLITE_SDK_FARM:-/tmp/opencode/panolite-sdk}"

# --- JDK 21 with javac from the Nix store -----------------------------------
if ! command -v javac >/dev/null 2>&1; then
  for d in /nix/store/*openjdk-21*/; do
    if [ -x "$d/bin/javac" ]; then export JAVA_HOME="$d"; break; fi
  done
fi
export JAVA_HOME="${JAVA_HOME:?no JDK found}"
export PATH="$JAVA_HOME/bin:$PATH"
echo "JAVA_HOME=$JAVA_HOME"

# --- patchelf + glibc ---------------------------------------------------------
PATCHELF=""
for p in /nix/store/*patchelf*/bin/patchelf; do [ -x "$p" ] && PATCHELF="$p" && break; done
[ -n "$PATCHELF" ] || { echo "patchelf not found in /nix/store" >&2; exit 1; }
LD_LINUX=""
for p in /nix/store/*glibc-*/lib/ld-linux-x86-64.so.2; do [ -e "$p" ] && LD_LINUX="$p" && break; done
[ -n "$LD_LINUX" ] || { echo "ld-linux not found" >&2; exit 1; }
GLIBC_LIB="$(dirname "$LD_LINUX")"

# --- SDK farm: symlinks + patched copy of build-tools -------------------------
mkdir -p "$FARM/build-tools/$BT_VERSION" "$FARM/platforms"
for plat in "$REAL_SDK/platforms/"*; do
  name="$(basename "$plat")"
  [ -e "$FARM/platforms/$name" ] || ln -s "$plat" "$FARM/platforms/$name"
done
for d in platform-tools licenses emulator sources skins fonts; do
  [ -e "$REAL_SDK/$d" ] && [ ! -e "$FARM/$d" ] && ln -s "$REAL_SDK/$d" "$FARM/$d"
done
# refresh patched copy of this build-tools version
rm -rf "$FARM/build-tools/$BT_VERSION"
cp -r "$REAL_SDK/build-tools/$BT_VERSION" "$FARM/build-tools/$BT_VERSION"
chmod -R u+w "$FARM/build-tools/$BT_VERSION"
for bin in "$FARM/build-tools/$BT_VERSION"/*; do
  [ -f "$bin" ] && [ -x "$bin" ] || continue
  if head -c 4 "$bin" | grep -q "$(printf '\177ELF')"; then
    "$PATCHELF" --set-interpreter "$LD_LINUX" \
      --set-rpath "$GLIBC_LIB:$FARM/build-tools/$BT_VERSION/lib64" "$bin" 2>/dev/null || true
  fi
done
export ANDROID_HOME="$FARM"
"$FARM/build-tools/$BT_VERSION/aapt2" version

# AGP by default runs the Maven aapt2 artifact (extracted from a cached jar
# into the Gradle transform cache on every build), not the SDK one. Patch the
# binary inside the cached linux jar so every extraction is already runnable.
# Idempotent: re-patching an already-patched binary is a no-op. The original
# jar is backed up once next to this script's work dir.
AAPT2_JAR="$(find "$HOME/.gradle/caches/modules-2" -name 'aapt2-*-linux.jar' 2>/dev/null | head -1)"
if [ -n "$AAPT2_JAR" ]; then
  WORK="$(mktemp -d /tmp/opencode/aapt2patch.XXXXXX)"
  UNZIP_BIN="$(command -v unzip || ls /nix/store/*unzip*/bin/unzip 2>/dev/null | head -1)"
  if [ -n "$UNZIP_BIN" ]; then
    (cd "$WORK" && "$UNZIP_BIN" -o -q "$AAPT2_JAR" aapt2)
    if [ -f "$WORK/aapt2" ]; then
      chmod u+w "$WORK/aapt2"
      "$PATCHELF" --set-interpreter "$LD_LINUX" --set-rpath "$GLIBC_LIB" "$WORK/aapt2" || true
      [ -f /tmp/opencode/aapt2-linux.jar.orig ] || cp "$AAPT2_JAR" /tmp/opencode/aapt2-linux.jar.orig
      chmod u+w "$AAPT2_JAR" || true
      (cd "$WORK" && "$JAVA_HOME/bin/jar" uf "$AAPT2_JAR" aapt2)
      echo "patched Maven aapt2 jar: $AAPT2_JAR"
    fi
  fi
  rm -rf "$WORK"
fi
# Also patch any already-extracted transform copies (best effort).
find "$HOME/.gradle/caches" -path '*transformed/aapt2-*-linux/aapt2' -type f 2>/dev/null | while read -r f; do
  chmod u+w "$f" 2>/dev/null || true
  "$PATCHELF" --set-interpreter "$LD_LINUX" --set-rpath "$GLIBC_LIB" "$f" 2>/dev/null || true
done

echo "sdk.dir=$FARM" > local.properties

GRADLE=(./gradlew --offline --no-daemon)
"${GRADLE[@]}" testDebugUnitTest assembleDebug assembleRelease "$@"

echo "--- APK sizes ---"
find app/build/outputs/apk -name '*.apk' -exec ls -lh {} +
for apk in $(find app/build/outputs/apk -name '*.apk'); do
  shopt -s nullglob
  size=$(stat -c%s "$apk")
  echo "$apk $size bytes ($((size / 1024)) KB)"
  if [ "$size" -gt $((10 * 1024 * 1024)) ]; then
    echo "::error::APK exceeds 10 MB" >&2; exit 1
  fi
done
