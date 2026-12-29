#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ORG_JSON_JAR:?Укажи путь к org.json:json:20240303}"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -cp "$ORG_JSON_JAR" -d "$out" tests/host/android/{content/SharedPreferences,os/Bundle}.java code/Compat166.java code/Montage{Draft,Library}.java tests/host/MontageLibraryTest.java
"${jdk}java" -cp "$out:$ORG_JSON_JAR" com.andrikmetal.eyelocal.MontageLibraryTest
