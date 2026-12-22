#!/bin/bash
set -eu
export PATH="${JAVA_HOME:-$HOME/tools/jdk21}/bin:$PATH"
mkdir -p build/tests
javac -d build/tests Tag.java Test.java Battle.java Check.java Performance.java PerformanceCheck.java
java -cp build/tests pk.pulsetag.ar.Test
java -cp build/tests pk.pulsetag.ar.Check
java -cp build/tests pk.pulsetag.ar.PerformanceCheck
