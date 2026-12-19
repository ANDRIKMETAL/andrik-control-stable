#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -encoding UTF-8 -d "$out" code/LegacyInventoryPolicy.java code/DuplicateFinderPolicy.java tests/DuplicateFinderPolicyTest.java
"${jdk}java" -cp "$out" com.andrikmetal.eyelocal.DuplicateFinderPolicyTest
if [[ -n ${ANDROID_HOME:-} && -r $ANDROID_HOME/platforms/android-35/android.jar ]]; then
 "${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -encoding UTF-8 -cp "$ANDROID_HOME/platforms/android-35/android.jar" -d "$out" code/LegacyInventoryPolicy.java code/LegacyInventory.java code/DuplicateFinderPolicy.java code/DuplicateFinder.java
 echo "DUPLICATE FINDER ANDROID 35 SOURCE COMPILED (no APK)"
fi
