#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?SDK path required}"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
jar="$ANDROID_HOME/platforms/android-35/android.jar"
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}javac" --release 17 -encoding UTF-8 -cp "$jar" -d "$tmp" \
 code/Compat166.java code/{MasterWav,MasterSignal,MasterBackend,AlbumTags163,MasterPresets,MasterAnalysis,MasterDsp,MasterFormats,MasterContent,AudioMarkerResampler,TrackLoudness,TrackMp3,TrackLevelBatch,TrackLevelDecoder}.java \
 tests/MasterAutoTest.java
"${jdk}java" -cp "$tmp:$jar" com.andrikmetal.eyelocal.MasterAutoTest
