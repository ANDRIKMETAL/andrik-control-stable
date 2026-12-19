#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" code/ProjectPreviewPolicy.java tests/ProjectPreviewPolicyTest.java code/AccentPolicy.java tests/AccentPolicyTest.java code/Brain.java code/Weights.java code/OcrQuality.java code/FilmChecks.java code/EyeActionPolicy.java code/PortableSettings.java code/LatestClipPolicy.java code/AudioOutputChecks.java code/JpegBatchPolicy.java code/SceneSelection.java code/MontagePolicy.java code/TimelinePolicy.java code/MasterPolicy.java code/ExportClock.java code/DipToBlackTiming.java code/PlaybackClock.java code/VpsProfile.java code/VpsReadPolicy.java tests/VpsReadPolicyTest.java code/MediaLibraryOrder.java tests/MediaLibraryOrderTest.java code/ClipQualityPolicy.java code/AudioQualityPolicy.java tests/ClipQualityPolicyTest.java tests/AudioQualityPolicyTest.java tests/VpsProfileTest.java tests/CoreTest.java tests/OcrQualityTest.java tests/FilmChecksTest.java tests/EyeActionPolicyTest.java tests/PortableSettingsTest.java tests/AudioOutputChecksTest.java tests/JpegBatchPolicyTest.java tests/SceneSelectionTest.java tests/MontagePolicyTest.java tests/TimelinePolicyTest.java tests/MontageEditorTest.java tests/MasterPolicyTest.java tests/ExportClockTest.java tests/DipToBlackTimingTest.java tests/PlaybackClockTest.java
for name in ProjectPreviewPolicyTest AccentPolicyTest CoreTest OcrQualityTest FilmChecksTest EyeActionPolicyTest PortableSettingsTest AudioOutputChecksTest JpegBatchPolicyTest SceneSelectionTest MontagePolicyTest TimelinePolicyTest MontageEditorTest MasterPolicyTest ExportClockTest DipToBlackTimingTest PlaybackClockTest VpsProfileTest ClipQualityPolicyTest AudioQualityPolicyTest MediaLibraryOrderTest VpsReadPolicyTest; do
  "${jdk}java" -cp "$out" "com.andrikmetal.eyelocal.$name"
done
