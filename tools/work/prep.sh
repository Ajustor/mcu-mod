#!/bin/bash
# Generated data, compilation, unit tests; prints only what is wrong, then the files not staged. Needs JAVA_HOME.
cd "$(git rev-parse --show-toplevel)" || exit 1; mkdir -p build
./gradlew runDatagen -q > build/dg.out 2>&1 || tail -20 build/dg.out
./gradlew gametestClasses test -q 2>&1 | grep "error:\|FAILED\|JAVA_HOME" | head
git status --short | grep -v "^[AMR]  " | head
