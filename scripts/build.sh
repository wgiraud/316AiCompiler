#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/classes
# Clear only this project's generated classes, not compilation output for users.
rm -rf build/classes
mkdir -p build/classes
mapfile -d '' sources < <(find src/main/java -name '*.java' -print0 | sort -z)
if command -v javac >/dev/null; then
  javac --release 21 -encoding UTF-8 -d build/classes "${sources[@]}"
else
  java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -d build/classes "${sources[@]}"
fi
if command -v jar >/dev/null; then
  jar --create --file build/316aicompiler.jar --main-class br.com.ai316.compiler.Main -C build/classes .
else
  java -m jdk.jartool/sun.tools.jar.Main --create --file build/316aicompiler.jar --main-class br.com.ai316.compiler.Main -C build/classes .
fi
echo "Gerado build/316aicompiler.jar"
