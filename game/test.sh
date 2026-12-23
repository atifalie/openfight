#!/bin/bash
set -eu
export PATH="${JAVA_HOME:-$HOME/tools/jdk21}/bin:$PATH"
mkdir -p build/tests
javac -d build/tests Tag.java Test.java Battle.java Check.java Performance.java PerformanceCheck.java Room.java RoomCheck.java Pose.java PoseCheck.java Squad.java SquadCheck.java TeamLook.java TeamLookCheck.java Practice.java PracticeCheck.java
java -cp build/tests pk.pulsetag.ar.PracticeCheck
java -cp build/tests pk.pulsetag.ar.Test
java -cp build/tests pk.pulsetag.ar.Check
java -cp build/tests pk.pulsetag.ar.PerformanceCheck
java -cp build/tests pk.pulsetag.ar.RoomCheck
java -cp build/tests pk.pulsetag.ar.PoseCheck
java -cp build/tests pk.pulsetag.ar.TeamLookCheck
java -cp build/tests pk.pulsetag.ar.SquadCheck
