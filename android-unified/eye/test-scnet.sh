#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ORT_JAVA_JAR:?Set host ONNX Runtime Java 1.23.2 jar}"
: "${SCNET_MODEL:?Set scnet.int8.onnx path matching the pinned SHA-256}"
: "${SCNET_PCM:?Set known stereo 44.1 kHz interleaved big-endian float PCM fixture, e.g. ffmpeg -i song.wav -ar 44100 -ac 2 -f f32be output.pcm}"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/out"
javac -cp "$ORT_JAVA_JAR" -d "$tmp/classes" code/ScnetSeparator.java tests/ScnetHostTest.java
java -Xmx256m -cp "$tmp/classes:$ORT_JAVA_JAR" com.andrikmetal.eyelocal.ScnetHostTest "$SCNET_MODEL" "$SCNET_PCM" "$tmp/out"
