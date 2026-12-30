#!/bin/bash
# Compile Forge and the simulator. Run after every change to Java code.
#   build.sh          everything: before a commit, and after a change outside the AI and our own classes
#   build.sh quick    only the AI and our own classes, when nothing else changed since the last full build
set -eo pipefail
. "$(dirname "$0")/env.sh"
timed "build.sh $*"
stamp=$POD/.tools/full-build

if [ "$1" = quick ]; then
  desktop=forge-gui-desktop/src
  others=$(cd "$ROOT" && { [ -e "$stamp" ] || echo "no full build yet"
    find forge-*/src forge-*/pom.xml pom.xml \( -name '*.java' -o -name pom.xml \) -newer "$stamp" 2>/dev/null \
      | grep -vE "^(forge-ai/src/main/|$desktop/(main|test)/java/forge/alexpod/|$desktop/test/java/forge/ai/)" || true; })
  if [ -z "$others" ]; then
    new=$QUICK.new
    rm -rf "$new"; mkdir -p "$new"; touch "$new/.built"
    cd "$ROOT/forge-gui-desktop"
    classpath=$(cat target/classpath.txt)
    compile() { "$JAVA_HOME/bin/javac" -nowarn -g --release 17 -encoding UTF-8 -proc:none -d "$(winpath "$new")" -cp "$(winpath "$new");target/classes;target/test-classes;$classpath" "@$1" 2>&1 \
      | { grep -v '^Note:' || true; }; }
    list=$(winpath "$POD/.tools/quick-files.txt")
    # All of the AI, not just the changed files: another class may use what changed.
    find ../forge-ai/src/main/java -name '*.java' > "$list"; compile "$list"
    ls src/{main,test}/java/forge/alexpod/*.java src/test/java/forge/ai/{AITest,PodAITest,*BehaviorTest}.java > "$list"; compile "$list"
    # Moved away first, so that play.sh never copies a half-deleted folder.
    rm -rf "$QUICK.old"; [ ! -e "$QUICK" ] || mv "$QUICK" "$QUICK.old"
    mv "$new" "$QUICK"; rm -rf "$QUICK.old"
    exit
  fi
  echo "Full build, because of:"; echo "$others" | head -5
fi

# play.sh waits while full-build.new is there, and plays an older copy after full-build.failed.
trap 'code=$?; [ ! -e "$stamp.new" ] || mv -f "$stamp.new" "$stamp.failed"; write_time $code' EXIT
touch "$stamp.new"
rm -rf "$QUICK" "$stamp.failed"
cd "$ROOT"  # Maven looks for its settings from here
"$POD/.tools/maven/bin/mvn" -B -q -T 4 -f "$(winpath "$ROOT/pom.xml")" "-Dmaven.repo.local=$(winpath "$POD/.tools/m2")" \
  -pl forge-gui-desktop -am test-compile dependency:build-classpath "-Dmdep.outputFile=target/classpath.txt"
mv "$stamp.new" "$stamp"
# Let one worker create Forge's data folders: several doing so at once get in each other's way.
forge_java forge.alexpod.TableWorker "$(winpath "$POD")" none none none none </dev/null >/dev/null 2>"$POD/.tools/first-start.log" \
  || { tail -20 "$POD/.tools/first-start.log"; exit 1; }
