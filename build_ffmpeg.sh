#!/bin/bash
# ব্যবহার: NDK=/path/to/ndk ./build_ffmpeg.sh /path/to/ffmpeg-src
set -e
SRC="$1"; OUT="$(pwd)/ffmpeg-out/arm64-v8a"
TC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
mkdir -p "$OUT"; cd "$SRC"
./configure \
  --prefix="$OUT" --target-os=android --arch=aarch64 --enable-cross-compile \
  --cc="$TC/aarch64-linux-android24-clang" --nm="$TC/llvm-nm" --ar="$TC/llvm-ar" \
  --ranlib="$TC/llvm-ranlib" --strip="$TC/llvm-strip" \
  --disable-everything --disable-programs --disable-doc --disable-debug \
  --disable-avdevice --disable-avfilter --disable-swscale --disable-swresample \
  --disable-network --disable-shared --enable-static --enable-pic --enable-small \
  --enable-protocol=file \
  --enable-demuxer=asf,rm,mxf,ape,tta,wv \
  --enable-parser=ac3,aac,mpegaudio,h264,mpeg4video,vc1
make -j"$(nproc)"
make install
