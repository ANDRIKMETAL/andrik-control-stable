#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to Android NDK r28c}"
toolchain="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
source="$tmp/lame-3.100.tar.gz"
if [[ -n ${LAME_SOURCE_ARCHIVE:-} ]]; then
 cp -- "$LAME_SOURCE_ARCHIVE" "$source"
else
 curl -fLsS --retry 3 'https://downloads.sourceforge.net/project/lame/lame/3.100/lame-3.100.tar.gz' -o "$source"
fi
echo "ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e  $source" | sha256sum -c
tar -xzf "$source" -C "$tmp"
for abi in arm64-v8a x86_64; do
 case "$abi" in arm64-v8a) host=aarch64-linux-android ;; x86_64) host=x86_64-linux-android;; esac
 cc="$toolchain/${host}34-clang"
 dir="$tmp/$abi"; mkdir -p "$dir"
 src="$tmp/lame-3.100"
 (
  cd "$dir"
  CC="$cc" AR="$toolchain/llvm-ar" RANLIB="$toolchain/llvm-ranlib" STRIP="$toolchain/llvm-strip" \
   CFLAGS='-O2 -fPIC -Wno-error=implicit-function-declaration -Wno-error=incompatible-function-pointer-types' \
   "$src/configure" --host="$host" --disable-frontend --disable-decoder --disable-shared --enable-static --disable-nasm
  make -C libmp3lame -j4
 )
 mkdir -p "jni-libs/$abi"
 "$cc" -shared -Wl,-soname,libandrik_lame.so -Wl,-z,max-page-size=16384 \
   -Wl,--whole-archive "$dir/libmp3lame/.libs/libmp3lame.a" -Wl,--no-whole-archive -lm \
   -o "jni-libs/$abi/libandrik_lame.so"
 "$cc" -shared -fPIC -O2 -Wl,-z,max-page-size=16384 -Wl,--no-undefined \
   -I"$src/include" native/andrik_mp3_jni.c "jni-libs/$abi/libandrik_lame.so" \
   -o "jni-libs/$abi/libandrik_mp3.so"
 "$toolchain/llvm-readelf" -d "jni-libs/$abi/libandrik_mp3.so" | grep -F 'libandrik_lame.so'
done
mkdir -p assets/licenses
cp "$tmp/lame-3.100/COPYING" assets/licenses/LAME-LGPL-2.0.txt
