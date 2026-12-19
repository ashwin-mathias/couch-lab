#!/usr/bin/env bash
# Builds the FFmpeg audio decoder for the Android TV app (3.2), in GitHub Actions.
#
# The app uses it only when the TV can neither pass a format to the receiver nor decode it itself
# (for example DTS on the Google TV dongle). FFmpeg is built as LGPL (no --enable-gpl), audio
# decoders only, and linked into one libffmpegJNI.so per ABI by media3's own decoder_ffmpeg
# extension at the same version as the player (1.4.1). Nothing here is committed: CI fetches the
# sources, and caches the result.
set -euo pipefail

MEDIA3_TAG=1.4.1
FFMPEG_BRANCH=release/6.0
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TP="$ROOT/third_party"
NDK="${ANDROID_NDK_HOME:-${ANDROID_NDK_LATEST_HOME:-}}"
[ -n "$NDK" ] || { echo "::error::No Android NDK found (ANDROID_NDK_HOME)"; exit 1; }

mkdir -p "$TP"
# If anything fails, leave no half-fetched extension behind: the app then builds without it (settings.gradle.kts).
trap 'echo "::warning::FFmpeg decoder not built; the app is built without software DTS decoding"; rm -rf "$TP/media"' ERR
if [ ! -d "$TP/media" ]; then
  # Only the decoder_ffmpeg folder is needed.
  git clone --depth 1 -b "$MEDIA3_TAG" --filter=blob:none --sparse https://github.com/androidx/media.git "$TP/media"
  git -C "$TP/media" sparse-checkout set libraries/decoder_ffmpeg
fi
[ -d "$TP/ffmpeg" ] || git clone --depth 1 -b "$FFMPEG_BRANCH" https://github.com/FFmpeg/FFmpeg.git "$TP/ffmpeg"

MODULE="$TP/media/libraries/decoder_ffmpeg/src/main"
cd "$MODULE/jni"
[ -e ffmpeg ] || ln -s "$TP/ffmpeg" ffmpeg
if [ -f ffmpeg/android-libs/arm64-v8a/libavcodec.a ] && [ -f ffmpeg/android-libs/armeabi-v7a/libavcodec.a ]; then
  echo "FFmpeg already built"; exit 0
fi
# Dolby (ac3, eac3, truehd/mlp) and DTS (dca), plus the common formats the platform may lack.
DECODERS=(ac3 eac3 dca mlp truehd aac mp3 opus flac vorbis alac pcm_mulaw pcm_alaw)
./build_ffmpeg.sh "$MODULE" "$NDK" linux-x86_64 21 "${DECODERS[@]}"
ls -la ffmpeg/android-libs/*/
