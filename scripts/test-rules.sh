#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
java_bin=${JAVA_HOME:+$JAVA_HOME/bin/}
export PATH="${java_bin:+$java_bin:}$PATH"
output=build/rules
mkdir -p "$output"
sources=app/src/main/java/br/com/maredevidro
javac --release 11 -encoding UTF-8 -d "$output" "$sources"/{Station,Match,Panel}.java \
    app/src/test/java/br/com/maredevidro/RulesTest.java
java -cp "$output" br.com.maredevidro.RulesTest
