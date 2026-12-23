#!/usr/bin/env bash
# No network, no modification of caller inputs. Requires authenticated model files and an ORT CPU Java jar.
set -euo pipefail
if [ "$#" -ne 3 ]; then echo "Usage: $0 /path/to/onnxruntime.jar /path/to/models /path/to/input-stereo-f32be-44100.pcm" >&2;exit 2;fi
jar=$(realpath "$1"); models=$(realpath "$2"); input=$(realpath "$3")
cd "$(dirname "$0")"; tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
(cd "$models" && sha256sum -c "$(realpath "$OLDPWD/third_party/spleeter5/5STEMS_CHECKSUMS.txt")")
jdk=${JAVA_HOME:+$JAVA_HOME/bin/}
"${jdk}java" -m jdk.compiler/com.sun.tools.javac.Main -cp "$jar" -d "$tmp" code/{SpleeterSeparator,ScnetSeparator}.java tests/Spleeter152HostTest.java
for n in 2 5; do "${jdk}java" -Xmx360m -cp "$jar:$tmp" com.andrikmetal.eyelocal.Spleeter152HostTest "$models" "$input" "$tmp/out$n" "$n" cancel; done
