#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" code/Brain.java code/Weights.java code/OcrQuality.java code/FilmChecks.java code/EyeActionPolicy.java code/PortableSettings.java code/LatestClipPolicy.java code/AudioOutputChecks.java code/JpegBatchPolicy.java code/SceneSelection.java tests/CoreTest.java tests/OcrQualityTest.java tests/FilmChecksTest.java tests/EyeActionPolicyTest.java tests/PortableSettingsTest.java tests/AudioOutputChecksTest.java tests/JpegBatchPolicyTest.java tests/SceneSelectionTest.java
for name in CoreTest OcrQualityTest FilmChecksTest EyeActionPolicyTest PortableSettingsTest AudioOutputChecksTest JpegBatchPolicyTest SceneSelectionTest; do
  "${jdk}java" -cp "$out" "com.andrikmetal.eyelocal.$name"
done
