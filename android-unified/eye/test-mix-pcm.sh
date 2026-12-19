#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Укажи ANDROID_HOME (SDK 35)}"
: "${MEDIA3_COMMON_JAR:?Укажи classes.jar из media3-common 1.6.1}"
: "${GUAVA_JAR:?Укажи Guava JAR из кэша Gradle}"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
cp="$MEDIA3_COMMON_JAR:$GUAVA_JAR:$ANDROID_HOME/platforms/android-35/android.jar"
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$cp" -d "$out" code/MontageGain.java code/TimelineMixPolicy.java tests/MixPcmTest.java
"${jdk}java" -cp "$out:$cp" com.andrikmetal.eyelocal.MixPcmTest
