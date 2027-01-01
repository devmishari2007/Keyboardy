#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -x "$HOME/workspace/android-toolchain/jdk/bin/java" ]; then
  export JAVA_HOME="$HOME/workspace/android-toolchain/jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
mkdir -p build/test-classes
javac -encoding UTF-8 -d build/test-classes \
  src/com/defha/keyboard/MiniJson.java \
  src/com/defha/keyboard/Dict.java \
  src/com/defha/keyboard/FreqDict.java \
  src/com/defha/keyboard/Logic.java \
  src/com/defha/keyboard/Layouts.java \
  src/com/defha/keyboard/Decorate.java \
  tests/LogicTests.java
java -cp build/test-classes com.defha.keyboard.LogicTests
