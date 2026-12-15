#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

if [[ $# -gt 1 || (${1:-} != "" && ${1:-} != test) ]]; then
    echo "Usage: bash build.sh [test]" >&2
    exit 2
fi

javac=javac
jar=jar
java=java
if [[ -n ${JAVA_HOME:-} ]]; then
    javac="$JAVA_HOME/bin/javac"
    jar="$JAVA_HOME/bin/jar"
    java="$JAVA_HOME/bin/java"
fi
if ! command -v "$javac" >/dev/null || ! command -v "$jar" >/dev/null; then
    echo "Install JDK 17 or later and set JAVA_HOME or add the JDK bin directory to PATH." >&2
    exit 1
fi

rm -rf build/classes build/test-classes
mkdir -p build/classes build/test-classes
"$javac" --release 17 -encoding UTF-8 -Xlint:all -Werror \
    -d build/classes src/main/java/library/*.java
"$jar" --create --file build/LibraryManagementSystem.jar --main-class library.Main \
    -C build/classes . -C src/main/resources .

if [[ ${1:-} == test ]]; then
    "$javac" --release 17 -encoding UTF-8 -Xlint:all -Werror \
        -cp build/classes -d build/test-classes src/test/java/library/*.java
    "$java" -Djava.util.logging.config.file=src/test/resources/logging.properties \
        -cp build/classes:build/test-classes library.LibrarySystemTest
fi
echo "Built build/LibraryManagementSystem.jar"
