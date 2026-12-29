#!/bin/bash
# Compile Forge and the simulator. Run after every change to Java code.
set -eo pipefail
. "$(dirname "$0")/env.sh"
"$POD/.tools/maven/bin/mvn" -B -q -T 4 -f "$(winpath "$ROOT/pom.xml")" "-Dmaven.repo.local=$(winpath "$POD/.tools/m2")" \
  -pl forge-gui-desktop -am test-compile dependency:build-classpath "-Dmdep.outputFile=target/classpath.txt"
# Let one worker create Forge's data folders: several doing so at once get in each other's way.
forge_java forge.alexpod.TableWorker "$(winpath "$POD")" none none none none </dev/null >/dev/null 2>"$POD/.tools/first-start.log" \
  || { tail -20 "$POD/.tools/first-start.log"; exit 1; }
