#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)";trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" code/Compat166.java code/StemEdits.java code/StemMix.java tests/StemEdits150Test.java
"${jdk}java" -cp "$out" com.andrikmetal.eyelocal.StemEdits150Test
