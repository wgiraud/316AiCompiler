#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash scripts/build.sh
mkdir -p build/test-classes
mapfile -d '' tests < <(find src/test/java -name '*.java' -print0 | sort -z)
if command -v javac >/dev/null; then
  javac --release 21 -encoding UTF-8 -cp build/classes -d build/test-classes "${tests[@]}"
else
  java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -cp build/classes -d build/test-classes "${tests[@]}"
fi
java -cp build/classes:build/test-classes br.com.ai316.compiler.CompilerTest
java -cp build/classes:build/test-classes br.com.ai316.compiler.ai.AiPromptTest
