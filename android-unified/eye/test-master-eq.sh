#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$out" code/MasterDsp.java tests/MasterEqShapeTest.java tests/MasterStudioEqTest.java
"${jdk}java" -cp "$out" com.andrikmetal.eyelocal.MasterEqShapeTest
"${jdk}java" -cp "$out" com.andrikmetal.eyelocal.MasterStudioEqTest
